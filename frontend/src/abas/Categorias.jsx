import { ChevronRight } from 'lucide-react';
import { IconeCategoria } from '../categorias.jsx';
import { reais } from '../formato.js';
import Meses from '../partes/Meses.jsx';

export default function Categorias({ resumo, categoriaDe, aoEscolherMes, aoIr }) {
  const maior = Math.max(...resumo.categorias.map((c) => c.total), 1);
  return (
    <>
      <header className="topo">
        <h1>Categorias</h1>
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
      </header>
      {resumo.categorias.length === 0
        ? <p className="nada">Nenhum gasto neste mês.</p>
        : (
          <>
            <p className="secundario">
              {reais(resumo.gastos)} em gastos. Toque em uma categoria para ver os lançamentos.
            </p>
            <ul className="cartao categorias">
              {resumo.categorias.map(({ categoria, total }) => (
                <li key={categoria}>
                  <button className="item" onClick={() => aoIr('lancamentos', categoria)}>
                    <IconeCategoria codigo={categoria} />
                    <span className="item-texto">
                      <span className="categoria-linha">
                        <span className="item-titulo">{categoriaDe[categoria].nome}</span>
                        <span className="numero">{reais(total)}</span>
                      </span>
                      <span className="trilho">
                        <span className="barra" style={{ width: `${(Math.max(total, 0) / maior) * 100}%` }} />
                      </span>
                      {resumo.gastos > 0 && (
                        <span className="item-detalhe">
                          {Math.round((Math.max(total, 0) / resumo.gastos) * 100)}% dos gastos
                        </span>
                      )}
                    </span>
                    <ChevronRight size={20} aria-hidden="true" />
                  </button>
                </li>
              ))}
            </ul>
          </>
        )}
    </>
  );
}
