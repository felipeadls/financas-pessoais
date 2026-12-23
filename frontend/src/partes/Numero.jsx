import { useEffect, useRef, useState } from 'react';
import { reaisCheios } from '../formato.js';

const DURACAO = 450;

/** Número grande que corre do valor antigo ao novo, para a mudança ser percebida. */
export default function Numero({ valor, className = '' }) {
  const [mostrado, setMostrado] = useState(valor);
  const atual = useRef(valor);

  useEffect(() => {
    const inicio = atual.current;
    if (inicio === valor || matchMedia('(prefers-reduced-motion: reduce)').matches) {
      atual.current = valor;
      setMostrado(valor);
      return undefined;
    }
    let quadro;
    const comeco = performance.now();
    const passo = (agora) => {
      const t = Math.min((agora - comeco) / DURACAO, 1);
      atual.current = t === 1 ? valor : inicio + (valor - inicio) * (1 - (1 - t) ** 3);
      setMostrado(atual.current);
      if (t < 1) quadro = requestAnimationFrame(passo);
    };
    quadro = requestAnimationFrame(passo);
    return () => cancelAnimationFrame(quadro);
  }, [valor]);

  return (
    <span className={`numero ${className}`}>
      <span aria-hidden="true">{reaisCheios(mostrado)}</span>
      <span className="so-leitor">{reaisCheios(valor)}</span>
    </span>
  );
}
