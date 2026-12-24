import { IconeCategoria } from '../categorias.jsx';
import { reaisCheios } from '../formato.js';

/** Lista de montantes, cada um com uma barra proporcional ao maior. linhas: [{ codigo, nome, total, nota? }] */
export default function Totais({ linhas, rodape }) {
  const maior = Math.max(...linhas.map((l) => l.total), 1);
  return (
    <ul className="cartao categorias">
      {linhas.map(({ codigo, nome, total, nota }) => (
        <li key={codigo} className="item">
          <IconeCategoria codigo={codigo} />
          <span className="item-texto">
            <span className="categoria-linha">
              <span className="item-titulo">{nome}</span>
              <span className="numero">{reaisCheios(total)}</span>
            </span>
            <span className="trilho" aria-hidden="true">
              <span className="barra" style={{ width: `${(Math.max(total, 0) / maior) * 100}%` }} />
            </span>
            {nota && <span className="total-nota">{nota}</span>}
          </span>
        </li>
      ))}
      {rodape && (
        <li className="item rodape-total"><span>{rodape.nome}</span><strong className="numero">{reaisCheios(rodape.total)}</strong></li>
      )}
    </ul>
  );
}
