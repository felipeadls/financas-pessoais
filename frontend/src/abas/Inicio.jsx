import { ArrowDownLeft, CircleHelp, CreditCard, Landmark, Layers, Send, ShoppingBag, Smartphone } from 'lucide-react';
import { dataEHora, diaCurto, faltaIdentificar, nomeDoMes, proximoEnvio, reais, reaisCheios } from '../formato.js';
import { IconeCategoria } from '../categorias.jsx';
import Acompanhados from '../partes/Acompanhados.jsx';
import Grafico from '../partes/Grafico.jsx';
import Meses from '../partes/Meses.jsx';
import Numero from '../partes/Numero.jsx';
import Quadro from '../partes/Quadro.jsx';
import { Item } from '../partes/Lista.jsx';

function comparar(resumo) {
  const anterior = resumo.historico.at(-2);
  if (!anterior || anterior.total <= 0) return null;
  const agora = resumo.historico.at(-1).total;
  const diferenca = agora - anterior.total;
  const base = `${resumo.totalDaFatura === null ? '' : 'a de '}${nomeDoMes(anterior.mes)}${resumo.aberta ? ' inteira' : ''}`;
  if (Math.abs(diferenca) < 1) return `Igual ${resumo.totalDaFatura === null ? 'a ' : ''}${base}.`;
  return `${reaisCheios(Math.abs(diferenca))} a ${diferenca < 0 ? 'menos' : 'mais'} que ${base}.`;
}

/** "Fecha em 13 de jan (faltam 21 dias). Vence em 20 de jan." */
function prazos(resumo) {
  if (resumo.totalDaFatura === null) return null;
  if (!resumo.aberta) return `Venceu em ${diaCurto(resumo.vencimento)}.`;
  const dias = Math.ceil((new Date(`${resumo.fim}T23:59:59`) - new Date()) / 86400000);
  const falta = dias > 1 ? ` (faltam ${dias} dias)` : dias === 1 ? ' (falta 1 dia)' : '';
  return `Junta compras até ${diaCurto(resumo.fim)}${falta}. Vence em ${diaCurto(resumo.vencimento)}.`;
}

const somar = (transacoes) => transacoes.reduce((soma, t) => soma + t.valor, 0);

export default function Inicio({ resumo, transacoes, categoriaDe, painel, aoEscolherMes, aoAbrir, aoIr, bancoEm, buscando }) {
  const gastos = transacoes.filter((t) => categoriaDe[t.categoria].tipo === 'GASTO');
  const naConta = -somar(gastos.filter((t) => t.conta === 'CONTA_CORRENTE'));
  const noCartao = -somar(gastos.filter((t) => t.conta === 'CARTAO_CREDITO'));
  const faturaPaga = somar(transacoes.filter((t) => t.conta === 'CARTAO_CREDITO' && t.categoria === 'PAGAMENTO_FATURA'));
  const pendente = painel.faturas.find((f) => !f.aberta);
  const semIdentificacao = transacoes.filter(faltaIdentificar).length;
  const comparacao = comparar(resumo);
  const emFatura = resumo.totalDaFatura !== null;
  const fatura = emFatura ? painel.faturas.find((f) => f.mes === resumo.mes) : null;

  return (
    <>
      <section className="capa">
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
        <div className="capa-corpo">
          <div>
            <h1>
              {emFatura ? (resumo.aberta ? 'Fatura até agora' : 'Total da fatura') : 'Você gastou'}
              <Numero valor={emFatura ? resumo.totalDaFatura : resumo.gastos} className="capa-valor" />
            </h1>
            {emFatura && <p>{prazos(resumo)}</p>}
            {comparacao && <p>{comparacao}</p>}
          </div>
          <Grafico meses={resumo.historico} atual={resumo.mes} aoEscolher={aoEscolherMes} />
        </div>
      </section>

      {bancoEm && (
        <p className="secundario conferencia" role="status">
          {buscando ? 'Procurando novidades…' : (
            <>Compras até <strong>{dataEHora(bancoEm)}</strong>, o último envio do Nubank. {proximoEnvio(bancoEm)}</>
          )}
        </p>
      )}

      {pendente?.falta >= 1 && (
        <button className="alerta" onClick={() => aoIr('cartao')}>
          <strong>Falta pagar {reais(pendente.falta)}</strong> da fatura de {nomeDoMes(pendente.mes)}. Ver fatura
        </button>
      )}

      {fatura && (
        <>
          <h2 className="titulo-quadros">O que forma esta fatura</h2>
          <div className="quadros">
            <Quadro cor="parcelas" Icone={Layers} titulo="Parcelas" valor={fatura.parcelas} aoAbrir={() => aoIr('cartao')} />
            <Quadro cor="compras" Icone={ShoppingBag} titulo="Gastos gerais" valor={fatura.compras}
              aoAbrir={() => aoIr('lancamentos', { onde: 'CARTAO_CREDITO', tipo: 'GASTO' })} />
            <Quadro cor="variaveis" Icone={Smartphone} titulo="Compras variáveis" valor={fatura.variaveis}
              nota="Pagas com Apple Pay" aoAbrir={() => aoIr('lancamentos', { variavel: true })} />
            {fatura.pix >= 1 && (
              <Quadro cor="pix" Icone={Send} titulo="Pix no crédito" valor={fatura.pix} aoAbrir={() => aoIr('cartao')} />
            )}
            {fatura.semDetalhe >= 1 && (
              <Quadro cor="tinta-2" Icone={CircleHelp} titulo="Sem detalhe" valor={fatura.semDetalhe}
                nota="O Nubank ainda não disse o que é" aoAbrir={() => aoIr('cartao')} />
            )}
            {fatura.semDetalhe <= -1 && (
              <Quadro cor="tinta-2" Icone={CircleHelp} titulo="Correção" valor={fatura.semDetalhe}
                nota="Um lançamento difere do banco" aoAbrir={() => aoIr('cartao')} />
            )}
            {Math.abs(fatura.ajustes) >= 1 && (
              <Quadro cor="tinta-2" Icone={CircleHelp} titulo="Ajustes" valor={fatura.ajustes}
                nota="Juros, adiantamentos e saldos" aoAbrir={() => aoIr('cartao')} />
            )}
          </div>
          <Acompanhados lista={resumo.acompanhados} categoriaDe={categoriaDe} aoEscolherMes={aoEscolherMes} aoIr={aoIr} />
          <h2 className="titulo-quadros">Na sua conta, no mesmo período</h2>
        </>
      )}
      <div className={fatura ? 'quadros quadros-3' : 'quadros'}>
        {!fatura && (
          <Quadro cor="cartao" Icone={CreditCard} titulo="No cartão" valor={noCartao}
            nota={faturaPaga > 0 ? `Pagou ${reaisCheios(faturaPaga)} de fatura` : null}
            aoAbrir={() => aoIr('lancamentos', { onde: 'CARTAO_CREDITO', tipo: 'GASTO' })} />
        )}
        <Quadro cor="conta" Icone={Landmark} titulo={fatura ? 'Gastou' : 'Na conta'} valor={naConta}
          nota={fatura && faturaPaga > 0 ? `Pagou ${reaisCheios(faturaPaga)} de fatura` : null}
          aoAbrir={() => aoIr('lancamentos', { onde: 'CONTA_CORRENTE', tipo: 'GASTO' })} />
        <Quadro cor="recebido" Icone={ArrowDownLeft} titulo="Recebeu" valor={resumo.entradas}
          aoAbrir={() => aoIr('lancamentos', { tipo: 'ENTRADA' })} />
        <Quadro cor="pix" Icone={Send} titulo="Pix enviado" valor={resumo.pixEnviado} nota="Não soma nos gastos"
          aoAbrir={() => aoIr('lancamentos', { categoria: 'PIX' })} />
      </div>

      {semIdentificacao > 0 && (
        <button className="convite" onClick={() => aoIr('lancamentos', { identificar: true })}>
          <span><strong>{semIdentificacao} {semIdentificacao === 1 ? 'lançamento' : 'lançamentos'}</strong> sem identificação {emFatura ? 'nesta fatura' : `em ${nomeDoMes(resumo.mes)}`}</span>
          <span className="identificar">Identificar</span>
        </button>
      )}

      <div className="duas-colunas">
        {resumo.categorias.length > 0 && (
          <section>
            <div className="cabecalho">
              <h2>Onde você mais gastou</h2>
              <button className="link" onClick={() => aoIr('categorias')}>Ver todas</button>
            </div>
            <ul className="cartao">
              {resumo.categorias.slice(0, 4).map(({ categoria, total }) => (
                <li key={categoria}>
                  <button className="item" onClick={() => aoIr('lancamentos', { categoria })}>
                    <IconeCategoria codigo={categoria} />
                    <span className="item-texto"><span className="item-titulo">{categoriaDe[categoria].nome}</span></span>
                    <span className="numero">{reaisCheios(total)}</span>
                  </button>
                </li>
              ))}
            </ul>
          </section>
        )}
        <section>
          <div className="cabecalho">
            <h2>Últimos lançamentos</h2>
            <button className="link" onClick={() => aoIr('lancamentos')}>Ver todos</button>
          </div>
          {transacoes.length === 0
            ? <p className="secundario">Nenhum lançamento neste período.</p>
            : (
              <ul className="cartao">
                {transacoes.slice(0, 4).map((t) => (
                  <Item key={t.id} transacao={t} categoria={categoriaDe[t.categoria]} aoAbrir={aoAbrir} />
                ))}
              </ul>
            )}
        </section>
      </div>
    </>
  );
}
