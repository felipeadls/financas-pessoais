import Numero from './Numero.jsx';

/** Um número para ler de relance. A cor é sempre a do assunto. */
export default function Quadro({ cor, Icone, titulo, valor, nota }) {
  return (
    <div className="quadro" style={{ '--cor': `var(--${cor})` }}>
      <span className="quadro-titulo"><Icone size={20} aria-hidden="true" /> {titulo}</span>
      <Numero valor={valor} className="quadro-valor" />
      {nota && <span className="quadro-nota">{nota}</span>}
    </div>
  );
}
