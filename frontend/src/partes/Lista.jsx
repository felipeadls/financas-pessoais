import { IconeCategoria } from '../categorias.jsx';
import { diaPorExtenso, faltaIdentificar, parcelaDe, reais, separarDescricao } from '../formato.js';

/** naFatura: dentro da fatura tudo faz parte do total, então o aviso de que não conta como gasto não cabe. */
export function Item({ transacao, categoria, aoAbrir, naFatura = false }) {
  const { titulo, detalhe } = separarDescricao(transacao.descricao);
  const parcela = parcelaDe(transacao);
  const fora = categoria.tipo === 'FORA_DO_TOTAL';
  const origem = (detalhe || (transacao.conta === 'CARTAO_CREDITO' ? 'Cartão' : 'Conta')).toLowerCase();
  const complemento = transacao.pessoa ? `${transacao.valor > 0 ? 'de' : 'para'} ${transacao.pessoa}`
    : transacao.anotacao ? titulo : origem;
  return (
    <li>
      <button className="item" onClick={() => aoAbrir(transacao)}>
        <IconeCategoria codigo={transacao.categoria} />
        <span className="item-texto">
          <span className="item-titulo">{transacao.anotacao || titulo}</span>
          {parcela && <span className="item-parcela">Parcela {parcela}</span>}
          <span className="item-detalhe">{categoria.nome}, {complemento}</span>
          {transacao.fonte && <span className="item-detalhe">Dinheiro de: {transacao.fonte}</span>}
        </span>
        <span className="item-valor">
          <span className={transacao.valor > 0 && !fora ? 'numero entrada' : 'numero'}>
            {transacao.valor > 0 ? '+' : ''}{reais(transacao.valor)}
          </span>
          {fora && !naFatura && <span className="item-detalhe">não conta</span>}
          {transacao.provisorio && <span className="item-detalhe">aguardando banco</span>}
          {faltaIdentificar(transacao) && <span className="identificar">Identificar</span>}
        </span>
      </button>
    </li>
  );
}

export function ListaPorDia({ transacoes, categoriaDe, aoAbrir }) {
  const dias = [...new Set(transacoes.map((t) => t.data))];
  return dias.map((dia) => {
    const doDia = transacoes.filter((t) => t.data === dia);
    const gasto = doDia
      .filter((t) => categoriaDe[t.categoria].tipo === 'GASTO')
      .reduce((soma, t) => soma - t.valor, 0);
    return (
      <section key={dia} className="dia">
        <h3>
          <span>{diaPorExtenso(dia)}</span>
          {gasto > 0 && <span className="numero">{reais(gasto)}</span>}
        </h3>
        <ul className="cartao">
          {doDia.map((t) => <Item key={t.id} transacao={t} categoria={categoriaDe[t.categoria]} aoAbrir={aoAbrir} />)}
        </ul>
      </section>
    );
  });
}
