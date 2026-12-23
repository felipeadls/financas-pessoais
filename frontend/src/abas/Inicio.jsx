import { mesCurto, nomeDoMes, reais } from '../formato.js';
import { IconeCategoria } from '../categorias.jsx';
import Conferir from '../partes/Conferir.jsx';
import Grafico from '../partes/Grafico.jsx';
import Meses from '../partes/Meses.jsx';
import { Item } from '../partes/Lista.jsx';

function comparar(resumo) {
  const anterior = resumo.historico.at(-2);
  if (!anterior || anterior.total <= 0) return null;
  const diferenca = resumo.gastos - anterior.total;
  const emAndamento = resumo.mes === new Date().toLocaleDateString('sv-SE').slice(0, 7);
  const base = emAndamento ? `${nomeDoMes(anterior.mes)} inteiro` : nomeDoMes(anterior.mes);
  if (Math.abs(diferenca) < 1) return `Igual a ${base}.`;
  return `${reais(Math.abs(diferenca))} a ${diferenca < 0 ? 'menos' : 'mais'} que ${base}.`;
}

export default function Inicio({ resumo, transacoes, categoriaDe, aoEscolherMes, aoAbrir, aoIr, aoMarcarComoMeu }) {
  const sobrou = resumo.entradas - resumo.gastos;
  const entreContas = transacoes
    .filter((t) => ['ENTRE_CONTAS', 'INVESTIMENTOS'].includes(t.categoria) && t.valor < 0)
    .reduce((soma, t) => soma - t.valor, 0);
  const gastoEm = (conta) => transacoes
    .filter((t) => t.conta === conta && categoriaDe[t.categoria].tipo === 'GASTO')
    .reduce((soma, t) => soma - t.valor, 0);
  const comparacao = comparar(resumo);

  return (
    <>
      <section className="capa">
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
        <div className="capa-corpo">
          <div>
            <h1>
              Você gastou
              <span className="capa-valor numero">{reais(resumo.gastos)}</span>
            </h1>
            {comparacao && <p>{comparacao}</p>}
          </div>
          <Grafico meses={resumo.historico} atual={resumo.mes} aoEscolher={aoEscolherMes} />
        </div>
      </section>

      <dl className="balanco">
        <div>
          <dt>No cartão</dt>
          <dd className="numero"><a href="#cartao">{reais(gastoEm('CARTAO_CREDITO'))}</a></dd>
        </div>
        <div>
          <dt>Na conta</dt>
          <dd className="numero">{reais(gastoEm('CONTA_CORRENTE'))}</dd>
        </div>
        <div>
          <dt>Recebeu</dt>
          <dd className="numero">{reais(resumo.entradas)}</dd>
        </div>
        <div>
          <dt>{sobrou >= 0 ? 'Sobrou' : 'Gastou além do que recebeu'}</dt>
          <dd className="numero">{reais(Math.abs(sobrou))}</dd>
        </div>
      </dl>
      {entreContas > 0 && (
        <p className="secundario nota">
          Outros {reais(entreContas)} só mudaram de lugar, entre contas suas ou investimentos. Não contam como gasto.
        </p>
      )}

      <Conferir transacoes={transacoes} aoMarcarComoMeu={aoMarcarComoMeu} />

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
                  <button className="item" onClick={() => aoIr('lancamentos', categoria)}>
                    <IconeCategoria codigo={categoria} />
                    <span className="item-texto"><span className="item-titulo">{categoriaDe[categoria].nome}</span></span>
                    <span className="numero">{reais(total)}</span>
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
            ? <p className="secundario">Nenhum lançamento em {mesCurto(resumo.mes)}.</p>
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
