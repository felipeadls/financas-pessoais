import { mesComAno, mesCurto, reais } from '../formato.js';

/** Gastos dos últimos seis meses. Cada barra também leva ao mês. */
export default function Grafico({ meses, atual, aoEscolher }) {
  const maior = Math.max(...meses.map((m) => m.total), 1);
  return (
    <div className="grafico" role="group" aria-label="Gastos por mês">
      {meses.map(({ mes, total }) => (
        <button key={mes} className="coluna" aria-current={mes === atual ? 'true' : undefined}
          aria-label={`${mesComAno(mes)}: ${reais(total)}`} onClick={() => aoEscolher(mes)}>
          <span className="espaco">
            <span className="valor">{reais(total)}</span>
            <span className="barra" style={{ height: `${(Math.max(total, 0) / maior) * 100}%` }} />
          </span>
          {mesCurto(mes)}
        </button>
      ))}
    </div>
  );
}
