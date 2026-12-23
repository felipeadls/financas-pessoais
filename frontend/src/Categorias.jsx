import { reais } from './formato.js';

export default function Categorias({ gastos, categorias, filtro, aoFiltrar }) {
  if (gastos.length === 0) return null;
  const maior = Math.max(...gastos.map((g) => g.total), 1);

  return (
    <section>
      <h2>Para onde foi</h2>
      <ul className="categorias">
        {gastos.map(({ categoria, total }) => (
          <li key={categoria}>
            <button aria-pressed={categoria === filtro} onClick={() => aoFiltrar(categoria)}>
              <span>{categorias.find((c) => c.codigo === categoria).nome}</span>
              <span className="numero">{reais(total)}</span>
              <span className="trilho">
                <span className="barra" style={{ width: `${(Math.max(total, 0) / maior) * 100}%` }} />
              </span>
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}
