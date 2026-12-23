import { ChevronLeft, ChevronRight } from 'lucide-react';
import { mesComAno, somarMes } from '../formato.js';

export default function Meses({ resumo, aoEscolher }) {
  return (
    <nav className="meses" aria-label="Mês">
      <button className="redondo" aria-label="Mês anterior" disabled={resumo.mes <= resumo.primeiroMes}
        onClick={() => aoEscolher(somarMes(resumo.mes, -1))}><ChevronLeft size={24} /></button>
      <span aria-live="polite">{mesComAno(resumo.mes)}</span>
      <button className="redondo" aria-label="Próximo mês" disabled={resumo.mes >= resumo.ultimoMes}
        onClick={() => aoEscolher(somarMes(resumo.mes, 1))}><ChevronRight size={24} /></button>
    </nav>
  );
}
