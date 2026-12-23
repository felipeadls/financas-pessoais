import { diaCurto, nomeDoMes, reais } from '../formato.js';
import Meses from '../partes/Meses.jsx';
import Parcelas from '../partes/Parcelas.jsx';
import { ListaPorDia } from '../partes/Lista.jsx';

const FATURAS_VISIVEIS = 6;

function Limite({ cartao }) {
  if (!(cartao.limite > 0) || cartao.disponivel === null) return null;
  const usado = Math.max(cartao.limite - cartao.disponivel, 0);
  return (
    <div className="limite">
      <p><strong className="numero">{reais(cartao.disponivel)}</strong> disponíveis de {reais(cartao.limite)}</p>
      <span className="trilho" aria-hidden="true">
        <span className="barra" style={{ width: `${Math.min((usado / cartao.limite) * 100, 100)}%` }} />
      </span>
      <p className="secundario">O limite usado inclui parcelas que ainda vão vencer.</p>
    </div>
  );
}

export default function Cartao({ resumo, transacoes, categoriaDe, cartoes, parcelamentos, aoEscolherMes, aoAbrir }) {
  const doCartao = transacoes.filter((t) => t.conta === 'CARTAO_CREDITO');
  const gastos = doCartao.filter((t) => categoriaDe[t.categoria].tipo === 'GASTO');
  const total = gastos.reduce((soma, t) => soma - t.valor, 0);
  const aberto = gastos.filter((t) => t.pendente).reduce((soma, t) => soma - t.valor, 0);

  return (
    <>
      <header className="topo">
        <h1>Cartão</h1>
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
      </header>

      <div className="cartao-topo">
        <section className="cartao bloco">
          <h2>Compras em {nomeDoMes(resumo.mes)}</h2>
          <p className="destaque numero">{reais(total)}</p>
          {aberto > 0 && <p className="secundario">{reais(aberto)} ainda em fatura aberta.</p>}
        </section>
        {cartoes.map((cartao, i) => (
          <section key={i} className="cartao bloco">
            <h2>{cartao.nome ?? 'Cartão de crédito'}</h2>
            <Limite cartao={cartao} />
            {cartao.faturas.length > 0 && (
              <>
                <h3>Faturas fechadas</h3>
                <ul className="faturas">
                  {cartao.faturas.slice(0, FATURAS_VISIVEIS).map((f) => (
                    <li key={f.vencimento}>
                      <span>Vencimento em {diaCurto(f.vencimento)}</span>
                      <strong className="numero">{reais(f.total)}</strong>
                    </li>
                  ))}
                </ul>
              </>
            )}
          </section>
        ))}
      </div>

      <Parcelas parcelamentos={parcelamentos} />

      <h2>Movimentação de {nomeDoMes(resumo.mes)}</h2>
      {doCartao.length > 0
        ? <ListaPorDia transacoes={doCartao} categoriaDe={categoriaDe} aoAbrir={aoAbrir} />
        : <p className="nada">Nenhuma compra no cartão em {nomeDoMes(resumo.mes)}.</p>}
    </>
  );
}
