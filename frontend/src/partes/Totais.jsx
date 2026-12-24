import { ChevronRight } from 'lucide-react';
import { IconeCategoria } from '../categorias.jsx';
import { reaisCheios } from '../formato.js';

function Linha({ codigo, nome, total, nota, aoAbrir, maior }) {
  const Caixa = aoAbrir ? 'button' : 'div';
  return (
    <Caixa className="item" onClick={aoAbrir}>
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
      {aoAbrir && <ChevronRight size={20} className="linha-seta" aria-hidden="true" />}
    </Caixa>
  );
}

/** Montantes, cada um com uma barra proporcional ao maior. linhas: [{ codigo, nome, total, nota?, aoAbrir? }] */
export default function Totais({ linhas, rodape }) {
  const maior = Math.max(...linhas.map((l) => l.total), 1);
  return (
    <ul className="cartao categorias">
      {linhas.map((linha) => <li key={linha.codigo}><Linha {...linha} maior={maior} /></li>)}
      {rodape && (
        <li className="item rodape-total"><span>{rodape.nome}</span><strong className="numero">{reaisCheios(rodape.total)}</strong></li>
      )}
    </ul>
  );
}
