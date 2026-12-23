import { mesComAno, mesCurto, reais } from './formato.js';

export default function Historico({ meses, atual, aoEscolher }) {
  const maior = Math.max(...meses.map((m) => m.total), 1);

  return (
    <section>
      <h2>Gastos por mês</h2>
      <div className="historico">
        {meses.map(({ mes, total }) => (
          <button
            key={mes}
            className="coluna"
            aria-current={mes === atual}
            aria-label={`${mesComAno(mes)}: ${reais(total)}`}
            onClick={() => aoEscolher(mes)}
          >
            <span className="espaco">
              <span className="valor">{reais(total)}</span>
              <span className="barra" style={{ height: `${(Math.max(total, 0) / maior) * 100}%` }} />
            </span>
            {mesCurto(mes)}
          </button>
        ))}
      </div>
    </section>
  );
}
