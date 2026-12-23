import { useState } from 'react';
import { ChevronDown } from 'lucide-react';
import { IconeCategoria } from '../categorias.jsx';
import { reaisCheios } from '../formato.js';
import Meses from '../partes/Meses.jsx';
import Numero from '../partes/Numero.jsx';
import { Item } from '../partes/Lista.jsx';

const MAIORES = 5;

export default function Categorias({ resumo, transacoes, categoriaDe, aoEscolherMes, aoAbrir, aoIr }) {
  const [aberta, setAberta] = useState(null);
  const maior = Math.max(...resumo.categorias.map((c) => c.total), 1);
  return (
    <>
      <header className="topo">
        <h1>Categorias</h1>
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
      </header>
      {resumo.categorias.length === 0
        ? <p className="nada">Nenhum gasto neste período.</p>
        : (
          <>
            <p className="total-da-aba"><Numero valor={resumo.gastos} /> em gastos</p>
            <ul className="cartao categorias">
              {resumo.categorias.map(({ categoria, total }) => {
                const dela = transacoes.filter((t) => t.categoria === categoria).sort((a, b) => a.valor - b.valor);
                return (
                  <li key={categoria}>
                    <button className="item" aria-expanded={aberta === categoria}
                      onClick={() => setAberta(aberta === categoria ? null : categoria)}>
                      <IconeCategoria codigo={categoria} />
                      <span className="item-texto">
                        <span className="categoria-linha">
                          <span className="item-titulo">{categoriaDe[categoria].nome}</span>
                          <span className="numero">{reaisCheios(total)}</span>
                        </span>
                        <span className="trilho">
                          <span className="barra" style={{ width: `${(Math.max(total, 0) / maior) * 100}%` }} />
                        </span>
                      </span>
                      <ChevronDown size={20} className="seta" aria-hidden="true" />
                    </button>
                    {aberta === categoria && (
                      <>
                        <ul className="linha-itens">
                          {dela.slice(0, MAIORES).map((t) => (
                            <Item key={t.id} transacao={t} categoria={categoriaDe[t.categoria]} aoAbrir={aoAbrir} />
                          ))}
                        </ul>
                        {dela.length > MAIORES && (
                          <button className="link linha-mais" onClick={() => aoIr('lancamentos', { categoria })}>
                            Ver os {dela.length} lançamentos
                          </button>
                        )}
                      </>
                    )}
                  </li>
                );
              })}
            </ul>
          </>
        )}
    </>
  );
}
