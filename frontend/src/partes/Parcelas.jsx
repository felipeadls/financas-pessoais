import { useEffect, useRef, useState } from 'react';
import { Pencil, X } from 'lucide-react';
import { buscarItensDaFatura, nomearCompra } from '../api.js';
import { nomeDoMes, numerosDaParcela, reais, reaisCheios, separarDescricao } from '../formato.js';

function quantoFalta({ parcela, totalParcelas, valor }) {
  const faltam = totalParcelas - parcela;
  if (faltam <= 0) return 'Última parcela';
  return `${faltam === 1 ? 'Falta 1' : `Faltam ${faltam}`}, ${reaisCheios(faltam * valor)} no total`;
}

const daFatura = ({ transacao: t, apelido }) => {
  const [parcela, totalParcelas] = numerosDaParcela(t) ?? [];
  return {
    descricao: t.descricao, nome: separarDescricao(t.descricao).titulo, apelido: apelido || t.anotacao,
    valor: -t.valor, parcela, totalParcelas,
  };
};
const daPrevisao = (p) => ({ ...p, descricao: p.nome, nome: separarDescricao(p.nome).titulo });

function Parcela({ parcela: p, aoNomear }) {
  const [texto, setTexto] = useState(null); // null enquanto não está editando
  const [ocupado, setOcupado] = useState(false);

  const salvar = async (e) => {
    e.preventDefault();
    setOcupado(true);
    if (await aoNomear(p, texto.trim())) setTexto(null);
    setOcupado(false);
  };

  return (
    <li>
      {texto === null ? (
        <span className="categoria-linha">
          <button className="parcela-nome" onClick={() => setTexto(p.apelido ?? '')} disabled={!p.totalParcelas}
            aria-label={`${p.apelido || p.nome}. Mudar o nome`}>
            <strong className="item-titulo">{p.apelido || p.nome}</strong>
            {p.totalParcelas && <Pencil size={16} aria-hidden="true" />}
          </button>
          <strong className="numero">{reais(p.valor)}</strong>
        </span>
      ) : (
        <form className="parcela-editar" onSubmit={salvar}>
          <label>
            Nome desta compra
            <input autoFocus maxLength={80} value={texto} placeholder={p.nome} onChange={(e) => setTexto(e.target.value)} />
          </label>
          <div className="acoes">
            <button className="botao" disabled={ocupado}>Salvar</button>
            <button type="button" className="link" disabled={ocupado} onClick={() => setTexto(null)}>Cancelar</button>
          </div>
          <p className="secundario">Vale para todas as parcelas desta compra. Deixe em branco para voltar ao nome do banco.</p>
        </form>
      )}
      {p.apelido && <span className="item-detalhe">{p.nome}</span>}
      {p.totalParcelas && (
        <>
          <span className="trilho" aria-hidden="true">
            <span className="barra" style={{ width: `${(p.parcela / p.totalParcelas) * 100}%` }} />
          </span>
          <span className="parcela-texto">
            <span>Parcela {p.parcela} de {p.totalParcelas}</span>
            <span>{quantoFalta(p)}</span>
          </span>
        </>
      )}
    </li>
  );
}

/**
 * Quais parcelas estão numa fatura e quantas ainda vêm depois dela. É o único total do app que abre em detalhes.
 * previstas: as de uma fatura que ainda não começou; sem elas, busca as que já entraram.
 */
export default function Parcelas({ mes, previstas, aoFechar, aoFalhar, aoMudar }) {
  const janela = useRef(null);
  const [parcelas, setParcelas] = useState(() => previstas?.map(daPrevisao) ?? null);

  useEffect(() => {
    janela.current.showModal();
    if (previstas) return;
    buscarItensDaFatura(mes)
      .then((itens) => setParcelas(itens.filter((i) => i.grupo === 'PARCELA').map(daFatura)
        .sort((a, b) => b.valor - a.valor)))
      .catch((e) => {
        aoFalhar(e);
        janela.current?.close();
      });
  }, [mes, previstas, aoFalhar]);

  const nomear = async (p, nome) => {
    try {
      await nomearCompra({ descricao: p.descricao, totalParcelas: p.totalParcelas, valor: p.valor, nome });
      setParcelas((atuais) => atuais.map((a) => (a === p ? { ...a, apelido: nome || null } : a)));
      await aoMudar();
      return true;
    } catch (e) {
      aoFalhar(e);
      return false;
    }
  };

  return (
    <dialog ref={janela} className="detalhe" aria-labelledby="titulo-parcelas" onClose={aoFechar}
      onClick={(e) => e.target === janela.current && janela.current.close()}>
      <div className="detalhe-corpo">
        <header>
          <h2 id="titulo-parcelas">Parcelas na fatura de {nomeDoMes(mes)}</h2>
          <button className="redondo" aria-label="Fechar" onClick={() => janela.current.close()}><X size={22} /></button>
        </header>
        {!parcelas && <p className="secundario" role="status">Carregando…</p>}
        {parcelas?.length === 0 && <p className="secundario">Nenhuma parcela nesta fatura.</p>}
        {parcelas?.length > 0 && (
          <ul className="parcelas">
            {parcelas.map((p, i) => <Parcela key={i} parcela={p} aoNomear={nomear} />)}
            <li className="categoria-linha">
              <strong>Total nesta fatura</strong>
              <strong className="numero">{reais(parcelas.reduce((soma, p) => soma + p.valor, 0))}</strong>
            </li>
          </ul>
        )}
      </div>
    </dialog>
  );
}
