import { ChevronRight } from 'lucide-react';
import Numero from './Numero.jsx';

/** Um número para ler de relance. A cor é sempre a do assunto. Só vira botão quando há algo para abrir. */
export default function Quadro({ cor, Icone, titulo, valor, nota, aoAbrir }) {
  const Caixa = aoAbrir ? 'button' : 'div';
  return (
    <Caixa className="quadro" style={{ '--cor': `var(--${cor})` }} onClick={aoAbrir}>
      <span className="quadro-titulo">
        <Icone size={20} aria-hidden="true" /> {titulo}
        {aoAbrir && <ChevronRight size={18} className="quadro-seta" aria-hidden="true" />}
      </span>
      <Numero valor={valor} className="quadro-valor" />
      {nota && <span className="quadro-nota">{nota}</span>}
    </Caixa>
  );
}
