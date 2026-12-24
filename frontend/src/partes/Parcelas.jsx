import { useEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { buscarItensDaFatura } from '../api.js';
import { nomeDoMes, numerosDaParcela, reais, reaisCheios, separarDescricao } from '../formato.js';

function quantoFalta([atual, total], valor) {
  const faltam = total - atual;
  if (faltam <= 0) return 'Última parcela';
  return `${faltam === 1 ? 'Falta 1' : `Faltam ${faltam}`}, ${reaisCheios(faltam * valor)} no total`;
}

/** Quais parcelas estão na fatura e quantas ainda vêm. É o único total do app que abre em detalhes. */
export default function Parcelas({ mes, aoFechar, aoFalhar }) {
  const janela = useRef(null);
  const [parcelas, setParcelas] = useState(null);

  useEffect(() => {
    janela.current.showModal();
    buscarItensDaFatura(mes)
      .then((itens) => setParcelas(itens.filter((i) => i.grupo === 'PARCELA').map((i) => i.transacao)
        .sort((a, b) => a.valor - b.valor)))
      .catch((e) => {
        aoFalhar(e);
        janela.current?.close();
      });
  }, [mes, aoFalhar]);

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
            {parcelas.map((t) => {
              const numeros = numerosDaParcela(t);
              return (
                <li key={t.id}>
                  <span className="categoria-linha">
                    <strong className="item-titulo">{t.anotacao || separarDescricao(t.descricao).titulo}</strong>
                    <strong className="numero">{reais(-t.valor)}</strong>
                  </span>
                  {numeros && (
                    <>
                      <span className="trilho" aria-hidden="true">
                        <span className="barra" style={{ width: `${(numeros[0] / numeros[1]) * 100}%` }} />
                      </span>
                      <span className="parcela-texto">
                        <span>Parcela {numeros.join(' de ')}</span>
                        <span>{quantoFalta(numeros, -t.valor)}</span>
                      </span>
                    </>
                  )}
                </li>
              );
            })}
            <li className="categoria-linha">
              <strong>Total nesta fatura</strong>
              <strong className="numero">{reais(-parcelas.reduce((soma, t) => soma + t.valor, 0))}</strong>
            </li>
          </ul>
        )}
      </div>
    </dialog>
  );
}
