import { IconeCategoria } from '../categorias.jsx';
import { diaPorExtenso, reais, separarDescricao } from '../formato.js';

const parcelas = (t) => (t.parcela && t.totalParcelas > 1 ? `${t.parcela} de ${t.totalParcelas}` : '');

export function Item({ transacao, categoria, aoAbrir }) {
  const { titulo, detalhe } = separarDescricao(transacao.descricao);
  const fora = categoria.tipo === 'FORA_DO_TOTAL';
  const origem = detalhe || (transacao.conta === 'CARTAO_CREDITO' ? 'Cartão' : 'Conta');
  return (
    <li>
      <button className="item" onClick={() => aoAbrir(transacao)}>
        <IconeCategoria codigo={transacao.categoria} />
        <span className="item-texto">
          <span className="item-titulo">{titulo}</span>
          <span className="item-detalhe">{[parcelas(transacao), categoria.nome, origem.toLowerCase()].filter(Boolean).join(', ')}</span>
        </span>
        <span className="item-valor">
          <span className={transacao.valor > 0 && !fora ? 'numero entrada' : 'numero'}>
            {transacao.valor > 0 ? '+' : ''}{reais(transacao.valor)}
          </span>
          {fora && <span className="item-detalhe">não conta</span>}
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
