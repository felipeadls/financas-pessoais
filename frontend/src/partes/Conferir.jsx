import { useState } from 'react';
import { diaCurto, reais, separarDescricao } from '../formato.js';

const LIMITE = 500;
const GUARDADO = 'pix-conferidos';

const lerConferidos = () => {
  try {
    return JSON.parse(localStorage.getItem(GUARDADO)) ?? [];
  } catch {
    return [];
  }
};

/** Pix alto pode ser gasto ou só dinheiro mudando de conta. Só a pessoa sabe, então o app pergunta. */
export default function Conferir({ transacoes, aoMarcarComoMeu }) {
  const [conferidos, setConferidos] = useState(lerConferidos);
  const [ocupado, setOcupado] = useState(false);
  const pendentes = transacoes
    .filter((t) => t.categoria === 'PIX' && t.valor <= -LIMITE && !conferidos.includes(t.id))
    .sort((a, b) => a.valor - b.valor);
  if (pendentes.length === 0) return null;

  const transacao = pendentes[0];
  const { titulo } = separarDescricao(transacao.descricao);

  const confirmarGasto = () => {
    const novos = [...conferidos, transacao.id];
    setConferidos(novos);
    try {
      localStorage.setItem(GUARDADO, JSON.stringify(novos));
    } catch {
      // Sem armazenamento, a pergunta volta na próxima visita
    }
  };

  const marcar = async () => {
    setOcupado(true);
    await aoMarcarComoMeu(transacao);
    setOcupado(false);
  };

  return (
    <section className="conferir" aria-labelledby="titulo-conferir">
      <h2 id="titulo-conferir">Esta transferência foi um gasto?</h2>
      <p><strong className="numero">{reais(-transacao.valor)}</strong> para {titulo}, em {diaCurto(transacao.data)}.</p>
      <div className="acoes">
        <button className="botao" disabled={ocupado} onClick={marcar}>Não, a conta é minha</button>
        <button className="botao botao-claro" disabled={ocupado} onClick={confirmarGasto}>Sim, foi gasto</button>
      </div>
      {pendentes.length > 1 && (
        <p className="secundario">Depois desta, {pendentes.length === 2 ? 'falta 1' : `faltam ${pendentes.length - 1}`}.</p>
      )}
    </section>
  );
}
