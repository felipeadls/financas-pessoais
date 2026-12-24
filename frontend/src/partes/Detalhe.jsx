import { useEffect, useRef, useState } from 'react';
import { Check, X } from 'lucide-react';
import { aplicarAosIguais, buscarSugestoes, identificar, marcarVariavel, mudarCategoria, removerLancamento } from '../api.js';
import { IconeCategoria } from '../categorias.jsx';
import { diaPorExtenso, parcelaDe, reais, separarDescricao } from '../formato.js';

const GRUPOS = [
  ['GASTO', 'Gastos'],
  ['TRANSFERENCIA', 'Pix, com total à parte'],
  ['ENTRADA', 'Entradas'],
  ['FORA_DO_TOTAL', 'Não contam nos totais'],
];

/** Mostra um lançamento, deixa dizer o que ele foi e trocar a categoria, com opção de desfazer e de repetir nos iguais. */
export default function Detalhe({ transacao, categorias, aoMudar, aoFalhar, aoFechar }) {
  const janela = useRef(null);
  const [atual, setAtual] = useState(transacao.categoria);
  const [iguais, setIguais] = useState(null); // null: nada mudou ainda
  const [memorizado, setMemorizado] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const [salvo, setSalvo] = useState({
    anotacao: transacao.anotacao ?? '', pessoa: transacao.pessoa ?? '', fonte: transacao.fonte ?? '',
  });
  const [campos, setCampos] = useState(salvo);
  const [acabouDeSalvar, setAcabouDeSalvar] = useState(false);
  const [variavel, setVariavel] = useState(transacao.variavel);
  const [confirmando, setConfirmando] = useState(false);
  const removido = useRef(false);
  const [sugestoes, setSugestoes] = useState({ pessoas: [], fontes: [] });
  const mudou = Object.keys(campos).some((c) => campos[c].trim() !== salvo[c]);
  const entrou = transacao.valor > 0;
  const { titulo, detalhe } = separarDescricao(transacao.descricao);
  const nome = categorias.find((c) => c.codigo === atual).nome;

  useEffect(() => {
    janela.current.showModal();
    // Sem as sugestões ainda dá para digitar
    buscarSugestoes().then(setSugestoes).catch(() => {});
  }, []);

  const preencher = (campo) => (e) => {
    setAcabouDeSalvar(false);
    setCampos({ ...campos, [campo]: e.target.value });
  };

  const gravar = async () => {
    const limpos = Object.fromEntries(Object.entries(campos).map(([c, v]) => [c, v.trim()]));
    await identificar(transacao.id, limpos);
    setSalvo(limpos);
    setCampos(limpos);
    setAcabouDeSalvar(true);
  };

  const salvar = (e) => {
    e.preventDefault();
    executar(gravar);
  };

  const alternarVariavel = () => executar(async () => {
    await marcarVariavel(transacao.id, !variavel);
    setVariavel(!variavel);
  });

  const remover = () => {
    if (!confirmando) {
      setConfirmando(true);
      return;
    }
    removido.current = true;
    executar(async () => {
      await removerLancamento(transacao.id);
      janela.current?.close();
    });
  };

  // Fechar não descarta o que foi digitado
  const fechar = async () => {
    aoFechar();
    if (!mudou || removido.current) return;
    try {
      await identificar(transacao.id, campos);
      await aoMudar();
    } catch (e) {
      aoFalhar(e);
    }
  };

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
      onClose={fechar}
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
        {transacao.provisorio && (
          <div className="provisorio">
            <p>Lançado na hora. Quando o Nubank enviar esta compra, a versão dele entra no lugar e mantém o que você identificou.</p>
            <button className="link" disabled={ocupado} onClick={remover}>
              {confirmando ? 'Toque de novo para remover' : 'Remover este lançamento'}
            </button>
          </div>
        )}
        {transacao.pendente && !transacao.provisorio && <p className="secundario">Ainda em fatura aberta. O banco pode ajustar o valor.</p>}
        {detalhe && <p className="secundario descricao-completa">{transacao.descricao}</p>}

        <form className="identificacao" onSubmit={salvar}>
          <h3>Identificar</h3>
          <label>
            Descrição
            <input value={campos.anotacao} maxLength={200} onChange={preencher('anotacao')}
              placeholder={entrou ? 'Ex.: site da padaria' : 'Ex.: presente da minha mãe'} />
          </label>
          <label>
            {entrou ? 'De quem veio' : 'Para onde foi'}
            <input value={campos.pessoa} maxLength={120} list="sugestoes-pessoas" onChange={preencher('pessoa')}
              placeholder={entrou ? 'Ex.: cliente, minha irmã' : 'Ex.: João, aluguel, outra conta'} />
          </label>
          {!entrou && (
            <label>
              De onde saiu o dinheiro
              <input value={campos.fonte} maxLength={120} list="sugestoes-fontes" onChange={preencher('fonte')}
                placeholder="Ex.: salário, freela, reserva" />
            </label>
          )}
          <datalist id="sugestoes-pessoas">{sugestoes.pessoas.map((p) => <option key={p} value={p} />)}</datalist>
          <datalist id="sugestoes-fontes">{sugestoes.fontes.map((f) => <option key={f} value={f} />)}</datalist>
          <div className="acoes">
            <button className="botao" disabled={ocupado || !mudou}>Salvar</button>
            <span role="status">{acabouDeSalvar && <><Check size={18} aria-hidden="true" /> Salvo</>}</span>
          </div>
        </form>

        {transacao.conta === 'CARTAO_CREDITO' && !parcelaDe(transacao) && (
          <label className="alternar">
            <span><strong>Compra variável</strong> Soma no grupo Compras variáveis da fatura</span>
            <input type="checkbox" checked={variavel} disabled={ocupado} onChange={alternarVariavel} />
          </label>
        )}

        <h3 className="titulo-categoria">Categoria</h3>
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
