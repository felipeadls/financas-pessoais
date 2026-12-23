import { ChevronLeft, ChevronRight } from 'lucide-react';
import { diaCurto, nomeDoPeriodo, somarMes } from '../formato.js';

export default function Meses({ resumo, aoEscolher }) {
  return (
    <nav className="meses" aria-label="Período">
      <button className="redondo" aria-label="Período anterior" disabled={resumo.mes <= resumo.primeiroMes}
        onClick={() => aoEscolher(somarMes(resumo.mes, -1))}><ChevronLeft size={24} /></button>
      <span aria-live="polite">
        {nomeDoPeriodo(resumo)}
        {resumo.totalDaFatura !== null && <small>{diaCurto(resumo.inicio)} a {diaCurto(resumo.fim)}</small>}
      </span>
      <button className="redondo" aria-label="Próximo período" disabled={resumo.mes >= resumo.ultimoMes}
        onClick={() => aoEscolher(somarMes(resumo.mes, 1))}><ChevronRight size={24} /></button>
    </nav>
  );
}
