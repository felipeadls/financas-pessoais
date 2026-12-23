import { diaPorExtenso, reais } from './formato.js';

const GRUPOS = [
  ['GASTO', 'Gastos'],
  ['ENTRADA', 'Entradas'],
  ['FORA_DO_TOTAL', 'Não entram no total'],
];

export default function Lancamentos({ transacoes, categorias, aoTrocar }) {
  if (transacoes.length === 0) return <p>Nenhum lançamento neste mês.</p>;

  const tipoDe = Object.fromEntries(categorias.map((c) => [c.codigo, c.tipo]));
  const dias = [...new Set(transacoes.map((t) => t.data))];

  return dias.map((dia) => (
    <div key={dia} className="dia">
      <h3>{diaPorExtenso(dia)}</h3>
      <ul>
        {transacoes.filter((t) => t.data === dia).map((t) => (
          <li key={t.id} className={tipoDe[t.categoria] === 'FORA_DO_TOTAL' ? 'lancamento apagado' : 'lancamento'}>
            <span className="descricao" title={t.descricao}>{t.descricao}</span>
            <span className={t.valor > 0 ? 'numero entrada' : 'numero'}>
              {t.valor > 0 ? '+' : ''}{reais(t.valor)}
            </span>
            <span className="detalhe">
              <select
                aria-label={`Categoria de ${t.descricao}`}
                value={t.categoria}
                onChange={(e) => aoTrocar(t, e.target.value)}
              >
                {GRUPOS.map(([tipo, nome]) => (
                  <optgroup key={tipo} label={nome}>
                    {categorias.filter((c) => c.tipo === tipo).map((c) => (
                      <option key={c.codigo} value={c.codigo}>{c.nome}</option>
                    ))}
                  </optgroup>
                ))}
              </select>
              <span>{t.conta === 'CARTAO_CREDITO' ? 'Cartão' : 'Conta'}</span>
            </span>
          </li>
        ))}
      </ul>
    </div>
  ));
}
