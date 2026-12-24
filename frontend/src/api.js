export class NaoAutenticado extends Error {}

async function chamar(caminho, opcoes) {
  let resposta;
  try {
    resposta = await fetch('/api' + caminho, opcoes);
  } catch {
    throw new Error('Sem conexão com o servidor. Confira se o back-end está rodando.');
  }
  if (resposta.status === 401) throw new NaoAutenticado('E-mail ou senha incorretos.');
  if (resposta.status === 423) throw new Error('Muitas tentativas erradas. Espere 15 minutos e tente de novo.');
  if (resposta.status === 413) throw new Error('Arquivo grande demais. O limite é 4 MB por envio.');
  if (!resposta.ok) {
    const corpo = await resposta.json().catch(() => ({}));
    throw new Error(corpo.mensagem ?? `O servidor respondeu com erro ${resposta.status}. Veja o console do back-end.`);
  }
  return resposta.status === 204 ? null : resposta.json();
}

export const buscarSituacaoDoCadastro = () => chamar('/cadastro');

export const cadastrar = (email, senha) =>
  chamar('/cadastro', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, senha }),
  });

export const entrar = (username, password) =>
  chamar('/login', { method: 'POST', body: new URLSearchParams({ username, password }) });

export const sair = () => chamar('/logout', { method: 'POST' });

export const buscarCategorias = () => chamar('/categorias');

export const buscarResumo = (mes) => chamar('/resumo' + (mes ? `?mes=${mes}` : ''));

export const buscarTransacoes = (mes) => chamar(`/transacoes?mes=${mes}`);

export const mudarCategoria = (id, categoria) =>
  chamar(`/transacoes/${id}/categoria`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ categoria }),
  });

export const identificar = (id, dados) =>
  chamar(`/transacoes/${id}/identificacao`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(dados),
  });

export const marcarVariavel = (id, variavel) =>
  chamar(`/transacoes/${id}/variavel`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ variavel }),
  });

export const buscarSugestoes = () => chamar('/sugestoes');

export const lancar = (dados) =>
  chamar('/celular/lancamentos', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(dados),
  });

export const removerLancamento = (id) => chamar(`/celular/lancamentos/${id}`, { method: 'DELETE' });

export const buscarIphone = () => chamar('/celular/chave');

export const criarChaveDoIphone = () => chamar('/celular/chave', { method: 'POST' });

export const desligarIphone = () => chamar('/celular/chave', { method: 'DELETE' });

export const aplicarAosIguais = (id) => chamar(`/transacoes/${id}/aplicar-aos-iguais`, { method: 'POST' });

export const buscarSincronizacao = () => chamar('/sincronizacao');

export const buscarCartoes = () => chamar('/cartoes');

export const buscarFaturas = () => chamar('/faturas');

export const buscarItensDaFatura = (mes) => chamar(`/faturas/${mes}`);

export const nomearCompra = (dados) =>
  chamar('/parcelas/nome', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(dados),
  });

export const sincronizar = () => chamar('/sincronizacao', { method: 'POST' });

export function importar(arquivos) {
  const corpo = new FormData();
  for (const arquivo of arquivos) corpo.append('arquivos', arquivo);
  return chamar('/importacoes', { method: 'POST', body: corpo });
}
