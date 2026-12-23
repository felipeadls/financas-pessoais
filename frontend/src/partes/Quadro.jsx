import { ChevronRight } from 'lucide-react';
import Numero from './Numero.jsx';

/** Um número para ler de relance. A cor é sempre a do assunto: cartão, conta, entrada ou Pix. */
export default function Quadro({ cor, Icone, titulo, valor, nota, aoAbrir }) {
  return (
    <button className="quadro" style={{ '--cor': `var(--${cor})` }} onClick={aoAbrir}>
      <span className="quadro-titulo"><Icone size={20} aria-hidden="true" /> {titulo} <ChevronRight size={18} aria-hidden="true" /></span>
      <Numero valor={valor} className="quadro-valor" />
      {nota && <span className="quadro-nota">{nota}</span>}
    </button>
  );
}
