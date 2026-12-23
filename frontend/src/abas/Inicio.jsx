import { ArrowDownLeft, CreditCard, Landmark, Send } from 'lucide-react';
import { faltaIdentificar, nomeDoMes, reais, reaisCheios } from '../formato.js';
import { IconeCategoria } from '../categorias.jsx';
import Grafico from '../partes/Grafico.jsx';
import Meses from '../partes/Meses.jsx';
import Numero from '../partes/Numero.jsx';
import Quadro from '../partes/Quadro.jsx';
import { Item } from '../partes/Lista.jsx';

function comparar(resumo) {
  const anterior = resumo.historico.at(-2);
  if (!anterior || anterior.total <= 0) return null;
  const diferenca = resumo.gastos - anterior.total;
  const emAndamento = resumo.mes === new Date().toLocaleDateString('sv-SE').slice(0, 7);
  const base = emAndamento ? `${nomeDoMes(anterior.mes)} inteiro` : nomeDoMes(anterior.mes);
  if (Math.abs(diferenca) < 1) return `Igual a ${base}.`;
  return `${reaisCheios(Math.abs(diferenca))} a ${diferenca < 0 ? 'menos' : 'mais'} que ${base}.`;
}

const somar = (transacoes) => transacoes.reduce((soma, t) => soma + t.valor, 0);

export default function Inicio({ resumo, transacoes, categoriaDe, painel, aoEscolherMes, aoAbrir, aoIr }) {
  const gastos = transacoes.filter((t) => categoriaDe[t.categoria].tipo === 'GASTO');
  const naConta = -somar(gastos.filter((t) => t.conta === 'CONTA_CORRENTE'));
  const noCartao = -somar(gastos.filter((t) => t.conta === 'CARTAO_CREDITO'));
  const faturaPaga = somar(transacoes.filter((t) => t.conta === 'CARTAO_CREDITO' && t.categoria === 'PAGAMENTO_FATURA'));
  const pendente = painel.faturas.find((f) => !f.aberta);
  const semIdentificacao = transacoes.filter(faltaIdentificar).length;
  const comparacao = comparar(resumo);

  return (
    <>
      <section className="capa">
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
        <div className="capa-corpo">
          <div>
            <h1>
              Você gastou
              <Numero valor={resumo.gastos} className="capa-valor" />
            </h1>
            {comparacao && <p>{comparacao}</p>}
          </div>
          <Grafico meses={resumo.historico} atual={resumo.mes} aoEscolher={aoEscolherMes} />
        </div>
      </section>

      {pendente?.falta >= 1 && (
        <button className="alerta" onClick={() => aoIr('cartao')}>
          <strong>Falta pagar {reais(pendente.falta)}</strong> da fatura de {nomeDoMes(pendente.mes)}. Ver fatura
        </button>
      )}

      <div className="quadros">
        <Quadro cor="cartao" Icone={CreditCard} titulo="No cartão" valor={noCartao}
          nota={faturaPaga > 0 ? `Pagou ${reaisCheios(faturaPaga)} de fatura` : null}
          aoAbrir={() => aoIr('lancamentos', { onde: 'CARTAO_CREDITO', tipo: 'GASTO' })} />
        <Quadro cor="conta" Icone={Landmark} titulo="Na conta" valor={naConta}
          aoAbrir={() => aoIr('lancamentos', { onde: 'CONTA_CORRENTE', tipo: 'GASTO' })} />
        <Quadro cor="recebido" Icone={ArrowDownLeft} titulo="Recebeu" valor={resumo.entradas}
          aoAbrir={() => aoIr('lancamentos', { tipo: 'ENTRADA' })} />
        <Quadro cor="pix" Icone={Send} titulo="Pix enviado" valor={resumo.pixEnviado} nota="Não soma nos gastos"
          aoAbrir={() => aoIr('lancamentos', { categoria: 'PIX' })} />
      </div>

      {semIdentificacao > 0 && (
        <button className="convite" onClick={() => aoIr('lancamentos', { identificar: true })}>
          <span><strong>{semIdentificacao} {semIdentificacao === 1 ? 'lançamento' : 'lançamentos'}</strong> sem identificação em {nomeDoMes(resumo.mes)}</span>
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
            ? <p className="secundario">Nenhum lançamento em {nomeDoMes(resumo.mes)}.</p>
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
