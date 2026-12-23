import { useState } from 'react';
import { IconeCategoria } from '../categorias.jsx';
import { mesComAno, reais } from '../formato.js';

const VISIVEIS = 5;
const MESES_VISIVEIS = 6;

/** Compras parceladas que ainda têm cobranças pela frente e quanto cada mês já tem comprometido. */
export default function Parcelas({ parcelamentos }) {
  const [todas, setTodas] = useState(false);
  const { compras, restante, proximosMeses } = parcelamentos;
  if (compras.length === 0) return null;
  const visiveis = todas ? compras : compras.slice(0, VISIVEIS);

  return (
    <section className="parcelas">
      <h2>Parcelas que faltam</h2>
      <p className="secundario">
        {reais(restante)} a pagar em {compras.length === 1 ? '1 compra' : `${compras.length} compras`}.
      </p>
      <ul className="cartao">
        {visiveis.map((c, i) => (
          <li key={i} className="item parcela">
            <IconeCategoria codigo={c.categoria} />
            <span className="item-texto">
              <span className="categoria-linha">
                <span className="item-titulo">{c.nome}</span>
                <strong className="numero">{c.parcela} de {c.total}</strong>
              </span>
              <span className="trilho" aria-hidden="true">
                <span className="barra" style={{ width: `${(c.parcela / c.total) * 100}%` }} />
              </span>
              <span className="parcela-texto">
                {c.faltam === 1 ? 'Falta 1' : `Faltam ${c.faltam}`} de {reais(c.valor)}, até {mesComAno(c.terminaEm)}
              </span>
              <span className="parcela-texto">Total que falta: {reais(c.restante)}</span>
            </span>
          </li>
        ))}
      </ul>
      {compras.length > VISIVEIS && (
        <button className="link" aria-expanded={todas} onClick={() => setTodas(!todas)}>
          {todas ? 'Mostrar menos' : `Ver as ${compras.length} compras`}
        </button>
      )}

      <h3>Já comprometido nos próximos meses</h3>
      <ul className="cartao faturas previsao">
        {proximosMeses.slice(0, MESES_VISIVEIS).map(({ mes, total }) => (
          <li key={mes}><span>{mesComAno(mes)}</span><strong className="numero">{reais(total)}</strong></li>
        ))}
      </ul>
      <p className="secundario nota">Previsão feita com o valor da última parcela. Compras novas não entram.</p>
    </section>
  );
}
