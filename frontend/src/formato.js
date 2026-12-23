const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

export const reais = (valor) => moeda.format(valor);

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

export function somarMes(mes, quantidade) {
  const [ano, m] = mes.split('-').map(Number);
  const total = ano * 12 + (m - 1) + quantidade;
  return `${Math.floor(total / 12)}-${String((total % 12) + 1).padStart(2, '0')}`;
}
