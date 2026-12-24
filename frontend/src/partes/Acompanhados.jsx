import { useState } from 'react';
import { ChevronDown } from 'lucide-react';
import { IconeCategoria } from '../categorias.jsx';
import { mesComAno, reais, reaisCheios } from '../formato.js';

/** Quanto vai em cada aplicativo por fatura, que é o mesmo que por mês. Toque para ver os meses anteriores. */
export default function Acompanhados({ lista, categoriaDe, aoEscolherMes, aoIr }) {
  const [aberto, setAberto] = useState(null);
  const total = lista.reduce((soma, a) => soma + a.total, 0);
  return (
    <section className="acompanhados">
      <div className="cabecalho">
        <h2>Delivery e corridas</h2>
        <strong className="numero">{reaisCheios(total)}</strong>
      </div>
      <ul className="cartao">
        {lista.map(({ categoria, total: gasto, media, historico }) => {
          const maior = Math.max(...historico.map((h) => h.total), 1);
          return (
            <li key={categoria}>
              <button className="item" aria-expanded={aberto === categoria}
                onClick={() => setAberto(aberto === categoria ? null : categoria)}>
                <IconeCategoria codigo={categoria} />
                <span className="item-texto">
                  <span className="item-titulo">{categoriaDe[categoria].nome}</span>
                  {media !== null && <span className="item-detalhe">Média de <span className="numero">{reaisCheios(media)}</span> por mês</span>}
                </span>
                <span className="numero">{reaisCheios(gasto)}</span>
                <ChevronDown size={20} className="seta" aria-hidden="true" />
              </button>
              {aberto === categoria && (
                <div className="linha-itens">
                  <ul className="meses-do-app">
                    {historico.toReversed().map((h) => (
                      <li key={h.mes}>
                        <button onClick={() => aoEscolherMes(h.mes)} aria-label={`${mesComAno(h.mes)}: ${reais(h.total)}. Abrir esta fatura`}>
                          <span>{mesComAno(h.mes)}</span>
                          <span className="numero">{reais(h.total)}</span>
                          <span className="trilho"><span className="barra" style={{ width: `${(Math.max(h.total, 0) / maior) * 100}%` }} /></span>
                        </button>
                      </li>
                    ))}
                  </ul>
                  <button className="link linha-mais" onClick={() => aoIr('lancamentos', { categoria })}>Ver um por um</button>
                </div>
              )}
            </li>
          );
        })}
      </ul>
    </section>
  );
}
