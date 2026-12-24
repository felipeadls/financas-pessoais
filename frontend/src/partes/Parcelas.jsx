import { useEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { buscarItensDaFatura } from '../api.js';
import { nomeDoMes, numerosDaParcela, reais, reaisCheios, separarDescricao } from '../formato.js';

function quantoFalta({ parcela, totalParcelas, valor }) {
  const faltam = totalParcelas - parcela;
  if (faltam <= 0) return 'Última parcela';
  return `${faltam === 1 ? 'Falta 1' : `Faltam ${faltam}`}, ${reaisCheios(faltam * valor)} no total`;
}

const daFatura = (t) => {
  const [parcela, totalParcelas] = numerosDaParcela(t) ?? [];
  return { nome: t.anotacao || separarDescricao(t.descricao).titulo, valor: -t.valor, parcela, totalParcelas };
};
const daPrevisao = (p) => ({ ...p, nome: separarDescricao(p.nome).titulo });

/**
 * Quais parcelas estão numa fatura e quantas ainda vêm depois dela. É o único total do app que abre em detalhes.
 * previstas: as de uma fatura que ainda não começou; sem elas, busca as que já entraram.
 */
export default function Parcelas({ mes, previstas, aoFechar, aoFalhar }) {
  const janela = useRef(null);
  const [parcelas, setParcelas] = useState(() => previstas?.map(daPrevisao) ?? null);

  useEffect(() => {
    janela.current.showModal();
    if (previstas) return;
    buscarItensDaFatura(mes)
      .then((itens) => setParcelas(itens.filter((i) => i.grupo === 'PARCELA').map((i) => daFatura(i.transacao))
        .sort((a, b) => b.valor - a.valor)))
      .catch((e) => {
        aoFalhar(e);
        janela.current?.close();
      });
  }, [mes, previstas, aoFalhar]);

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
            {parcelas.map((p, i) => (
              <li key={i}>
                <span className="categoria-linha">
                  <strong className="item-titulo">{p.nome}</strong>
                  <strong className="numero">{reais(p.valor)}</strong>
                </span>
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
            ))}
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
