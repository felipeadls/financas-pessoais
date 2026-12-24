const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

const moedaCheia = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL', maximumFractionDigits: 0 });

// Somar zero evita "-R$ 0", que é como o zero negativo sai formatado
export const reais = (valor) => moeda.format(valor + 0);

/** Sem centavos, para os números grandes que são lidos de relance. */
export const reaisCheios = (valor) => moedaCheia.format(Math.round(valor) + 0);

// Meio-dia evita que o fuso horário jogue a data para o dia anterior
const data = (iso) => new Date(`${iso}T12:00:00`);

export const nomeDoMes = (mes) => data(`${mes}-01`).toLocaleDateString('pt-BR', { month: 'long' });

export const mesCurto = (mes) =>
  data(`${mes}-01`).toLocaleDateString('pt-BR', { month: 'short' }).replace('.', '');

export const mesComAno = (mes) => `${nomeDoMes(mes)} de ${mes.slice(0, 4)}`;

export const diaPorExtenso = (iso) =>
  data(iso).toLocaleDateString('pt-BR', { day: 'numeric', month: 'long', weekday: 'long' });

export const dataEHora = (iso) =>
  new Date(iso).toLocaleString('pt-BR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });

/** O Meu Pluggy recebe os dados do banco a cada 24 horas. */
export const proximoEnvio = (iso) => {
  const proximo = new Date(new Date(iso).getTime() + 86400000);
  return proximo < new Date() ? 'O próximo deve chegar a qualquer momento.' : `O próximo deve chegar por volta de ${dataEHora(proximo)}.`;
};

export function somarMes(mes, quantidade) {
  const [ano, m] = mes.split('-').map(Number);
  const total = ano * 12 + (m - 1) + quantidade;
  return `${Math.floor(total / 12)}-${String((total % 12) + 1).padStart(2, '0')}`;
}

export const diaCurto = (iso) => data(iso).toLocaleDateString('pt-BR', { day: 'numeric', month: 'short' }).replace('.', '');

const TIPO_DE_OPERACAO = /^(transfer|compra|pagamento|pix|valor|boleto|d[ée]bito|estorno|reembolso)/i;

const PARCELA_NO_FIM = /[\s\-|]*(?:parcela|parc\.?)?\s*\b\d{1,2}\s*(?:\/|de)\s*\d{1,2}\s*$/i;

/** "Compra no débito - Padaria Central" vira título "Padaria Central" e detalhe "Compra no débito". */
export function separarDescricao(original) {
  const descricao = original.replace(PARCELA_NO_FIM, '').trim() || original;
  const partes = descricao.split(/\s+-\s+|\|/).map((p) => p.trim()).filter(Boolean);
  return partes.length > 1 && TIPO_DE_OPERACAO.test(partes[0])
    ? { titulo: partes[1], detalhe: partes[0] }
    : { titulo: descricao, detalhe: '' };
}

const SEM_DONO = ['PIX', 'PIX_CREDITO', 'OUTROS', 'OUTRAS_ENTRADAS'];

/** O banco não explica Pix e compras sem categoria; só a pessoa sabe o que foram. */
export const faltaIdentificar = (t) => SEM_DONO.includes(t.categoria) && !t.anotacao && !t.pessoa && !t.fonte;

/** "Fatura de janeiro" ou, sem faturas do banco, só o mês. */
export const nomeDoPeriodo = (resumo) =>
  resumo.totalDaFatura === null ? mesComAno(resumo.mes) : `Fatura de ${nomeDoMes(resumo.mes)}`;

export const semAcento = (texto) => texto.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/** [5, 12], do banco ou da própria descrição; null quando a compra não é parcelada. */
export function numerosDaParcela({ parcela, totalParcelas, descricao }) {
  if (totalParcelas > 1) return [parcela, totalParcelas];
  const achado = descricao.match(/(?:parcela|parc\.?)\s*(\d{1,2})\s*(?:\/|de)\s*(\d{1,2})\s*$/i);
  return achado ? [Number(achado[1]), Number(achado[2])] : null;
}

/** "5 de 12", ou vazio. */
export const parcelaDe = (transacao) => numerosDaParcela(transacao)?.join(' de ') ?? '';
