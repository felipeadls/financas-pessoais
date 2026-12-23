import { useEffect, useRef, useState } from 'react';
import { Check, X } from 'lucide-react';
import { aplicarAosIguais, mudarCategoria } from '../api.js';
import { IconeCategoria } from '../categorias.jsx';
import { diaPorExtenso, parcelaDe, reais, separarDescricao } from '../formato.js';

const GRUPOS = [
  ['GASTO', 'Gastos'],
  ['TRANSFERENCIA', 'Pix, com total à parte'],
  ['ENTRADA', 'Entradas'],
  ['FORA_DO_TOTAL', 'Não contam nos totais'],
];

/** Mostra um lançamento e deixa trocar a categoria, com opção de desfazer e de repetir nos iguais. */
export default function Detalhe({ transacao, categorias, aoMudar, aoFalhar, aoFechar }) {
  const janela = useRef(null);
  const [atual, setAtual] = useState(transacao.categoria);
  const [iguais, setIguais] = useState(null); // null: nada mudou ainda
  const [memorizado, setMemorizado] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const { titulo, detalhe } = separarDescricao(transacao.descricao);
  const nome = categorias.find((c) => c.codigo === atual).nome;

  useEffect(() => {
    janela.current.showModal();
  }, []);

  const executar = async (acao) => {
    setOcupado(true);
    try {
      await acao();
      await aoMudar();
    } catch (e) {
      aoFalhar(e);
      janela.current?.close();
    } finally {
      setOcupado(false);
    }
  };

  const escolher = (codigo) => executar(async () => {
    const resposta = await mudarCategoria(transacao.id, codigo);
    setAtual(codigo);
    setMemorizado(false);
    setIguais(codigo === transacao.categoria ? null : resposta.iguais);
  });

  const repetir = () => executar(async () => {
    await aplicarAosIguais(transacao.id);
    setMemorizado(true);
  });

  return (
    <dialog
      ref={janela}
      className="detalhe"
      aria-labelledby="titulo-detalhe"
      onClose={aoFechar}
      onClick={(e) => e.target === janela.current && janela.current.close()}
    >
      <div className="detalhe-corpo">
        <header>
          <h2 id="titulo-detalhe">{titulo}</h2>
          <button className="redondo" aria-label="Fechar" onClick={() => janela.current.close()}><X size={22} /></button>
        </header>
        <p className="detalhe-valor numero">{transacao.valor > 0 ? '+' : ''}{reais(transacao.valor)}</p>
        <p className="secundario">
          {diaPorExtenso(transacao.data)}, {transacao.conta === 'CARTAO_CREDITO' ? 'no cartão de crédito' : 'na conta'}
        </p>
        {parcelaDe(transacao) && (
          <p className="secundario">Parcela {parcelaDe(transacao)}</p>
        )}
        {transacao.pendente && <p className="secundario">Ainda em fatura aberta. O banco pode ajustar o valor.</p>}
        {detalhe && <p className="secundario descricao-completa">{transacao.descricao}</p>}

        {iguais !== null && (
          <div className="confirmacao" role="status">
            <p><Check size={18} aria-hidden="true" /> {memorizado
              ? `Pronto. Os próximos já entram como ${nome}.`
              : `Agora é ${nome}.`}</p>
            {!memorizado && (
              <div className="acoes">
                <button className="botao" disabled={ocupado} onClick={repetir}>
                  {iguais > 0
                    ? `Mudar também ${iguais === 1 ? 'o outro igual' : `os outros ${iguais} iguais`} e os próximos`
                    : 'Usar sempre esta categoria'}
                </button>
                <button className="link" disabled={ocupado} onClick={() => escolher(transacao.categoria)}>Desfazer</button>
              </div>
            )}
          </div>
        )}

        {GRUPOS.map(([tipo, rotulo]) => (
          <fieldset key={tipo} disabled={ocupado}>
            <legend>{rotulo}</legend>
            <div className="opcoes">
              {categorias.filter((c) => c.tipo === tipo).map((c) => (
                <label key={c.codigo} className="opcao">
                  <input type="radio" name="categoria" checked={c.codigo === atual} onChange={() => escolher(c.codigo)} />
                  <IconeCategoria codigo={c.codigo} />
                  <span>{c.nome}</span>
                </label>
              ))}
            </div>
          </fieldset>
        ))}
      </div>
    </dialog>
  );
}
