import { mesComAno, mesCurto, reais } from '../formato.js';

/** Total das últimas seis faturas. Cada barra também leva à fatura. */
export default function Grafico({ meses, atual, aoEscolher }) {
  const maior = Math.max(...meses.map((m) => m.total), 1);
  return (
    <div className="grafico" role="group" aria-label="Total por fatura">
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
