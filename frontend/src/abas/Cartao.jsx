import { ChevronRight } from 'lucide-react';
import { dataEHora, diaCurto, mesComAno, nomeDoMes, reais, reaisCheios } from '../formato.js';
import Meses from '../partes/Meses.jsx';
import Numero from '../partes/Numero.jsx';
import Totais from '../partes/Totais.jsx';

const GRUPOS = { PARCELA: 'Parcelas', VARIAVEL: 'Compras variáveis', PIX: 'Pix no crédito' };
const ICONES = { PIX: 'PIX_CREDITO' };
const NOTAS = { VARIAVEL: 'Pagas com Apple Pay', PARCELA: 'Toque para ver quais são' };
// O que a pessoa pediu para acompanhar aparece mesmo zerado
const SEMPRE = ['APPS_DE_COMIDA', 'CORRIDAS', 'ASSINATURAS'];

function dividir(fatura, categoriaDe, aoVerParcelas) {
  const linhas = fatura.partes.map(({ grupo, categoria, total }) => (categoria
    ? { codigo: categoria, nome: categoriaDe[categoria].nome, total }
    : { codigo: ICONES[grupo] ?? grupo, nome: GRUPOS[grupo], total, nota: NOTAS[grupo], aoAbrir: grupo === 'PARCELA' ? () => aoVerParcelas(fatura.mes) : undefined }));
  for (const codigo of SEMPRE) {
    if (!linhas.some((l) => l.codigo === codigo)) linhas.push({ codigo, nome: categoriaDe[codigo].nome, total: 0 });
  }
  if (fatura.semDetalhe >= 1) {
    linhas.push({ codigo: 'SEM_DETALHE', nome: 'Ainda sem nome', total: fatura.semDetalhe, nota: 'O Nubank já cobra, mas não disse de qual loja' });
  } else if (fatura.semDetalhe <= -1) {
    linhas.push({ codigo: 'AJUSTES', nome: 'Correção do banco', total: fatura.semDetalhe, nota: 'Um lançamento feito na hora difere do banco. Confira em Ajustes' });
  }
  if (Math.abs(fatura.ajustes) >= 1) {
    linhas.push({ codigo: 'AJUSTES', nome: 'Juros e ajustes', total: fatura.ajustes, nota: 'Juros, saldo anterior e pagamentos adiantados' });
  }
  return linhas;
}

function situacao(f) {
  if (f.aberta) {
    if (f.pago >= 1) return `Aberta. Você já adiantou ${reais(f.pago)}.`;
    return f.previsto >= 1
      ? `Aberta. Até fechar, ainda entram ${reaisCheios(f.previsto)} de parcelas.`
      : 'Aberta. O total muda a cada compra.';
  }
  const vencimento = f.vencimento ? `Venceu em ${diaCurto(f.vencimento)}.` : '';
  if (f.falta >= 1) return `${vencimento} Você pagou ${reais(f.pago)}.`;
  return f.pago > 0 ? `${vencimento} Paga.` : vencimento;
}

export default function Cartao({ painel, resumo, cartoes, categoriaDe, aoEscolherMes, aoVerParcelas }) {
  const fatura = painel.faturas.find((f) => f.mes === resumo.mes);
  const bancoEm = cartoes.map((c) => c.atualizadoEm).filter(Boolean).sort()[0];
  const comLimite = cartoes.filter((c) => c.limite > 0 && c.disponivel !== null);
  return (
    <>
      <header className="topo">
        <h1>Cartão</h1>
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
      </header>
      {!fatura ? <p className="nada">Nenhuma compra no cartão neste período.</p> : (
        <>
          <section className="fatura">
            <h2>Fatura de {nomeDoMes(fatura.mes)}</h2>
            <Numero valor={fatura.total} className="fatura-valor" />
            <p>{situacao(fatura)}</p>
            {fatura.falta >= 1 && (
              <p className="falta">
                {fatura === painel.faturas.find((f) => !f.aberta)
                  ? <>Falta pagar <strong className="numero">{reais(fatura.falta)}</strong></>
                  : <>Ficaram <strong className="numero">{reais(fatura.falta)}</strong> para as faturas seguintes</>}
              </p>
            )}
          </section>
          <h2 className="titulo-quadros">O que tem nesta fatura</h2>
          <Totais linhas={dividir(fatura, categoriaDe, aoVerParcelas)} rodape={{ nome: 'Total da fatura', total: fatura.total }} />
          <p className="secundario conferencia">
            Total exato: <strong className="numero">{reais(fatura.total)}</strong>.
            {fatura.aberta && bancoEm && ` Dados enviados pelo Nubank em ${dataEHora(bancoEm)}.`}
          </p>
        </>
      )}
      <div className="duas-colunas">
        {painel.proximas.length > 0 && (
          <section>
            <h2>Parcelas das próximas faturas</h2>
            <p className="secundario">Toque em um mês para ver quais entram nele.</p>
            <ul className="cartao valores">
              {painel.proximas.map((p) => (
                <li key={p.mes}>
                  <button onClick={() => aoVerParcelas(p.mes, p.parcelas)}>
                    <span>{mesComAno(p.mes)}</span>
                    <strong className="numero">{reaisCheios(p.total)}</strong>
                    <ChevronRight size={20} className="linha-seta" aria-hidden="true" />
                  </button>
                </li>
              ))}
              <li><span>Falta pagar em parcelas</span><strong className="numero">{reaisCheios(painel.restante)}</strong></li>
            </ul>
          </section>
        )}
        {comLimite.map((c, i) => (
          <section key={i}>
            <h2>Limite</h2>
            <div className="cartao bloco limite">
              <p><strong className="numero">{reaisCheios(c.disponivel)}</strong> livres de {reaisCheios(c.limite)}</p>
              <span className="trilho" aria-hidden="true">
                <span className="barra" style={{ width: `${Math.min(Math.max(1 - c.disponivel / c.limite, 0), 1) * 100}%` }} />
              </span>
            </div>
          </section>
        ))}
      </div>
    </>
  );
}
