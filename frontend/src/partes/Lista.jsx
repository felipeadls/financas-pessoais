import { IconeCategoria } from '../categorias.jsx';
import { diaCurto, faltaIdentificar, parcelaDe, reais, separarDescricao } from '../formato.js';

export function Item({ transacao, categoria, aoAbrir }) {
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
          <span className="item-detalhe">{diaCurto(transacao.data)}, {complemento}</span>
          {transacao.fonte && <span className="item-detalhe">Dinheiro de: {transacao.fonte}</span>}
        </span>
        <span className="item-valor">
          <span className={transacao.valor > 0 && !fora ? 'numero entrada' : 'numero'}>
            {transacao.valor > 0 ? '+' : ''}{reais(transacao.valor)}
          </span>
          {fora && <span className="item-detalhe">não conta</span>}
          {transacao.provisorio && <span className="item-detalhe">aguardando banco</span>}
          {faltaIdentificar(transacao) && <span className="identificar">Identificar</span>}
        </span>
      </button>
    </li>
  );
}
