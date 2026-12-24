import { faltaIdentificar } from '../formato.js';
import { Item } from './Lista.jsx';

/** O que só a pessoa pode resolver: explicar um Pix ou tirar um lançamento que o banco não confirmou. */
export default function Conferir({ transacoes, categoriaDe, aoAbrir }) {
  const lista = transacoes.filter((t) => t.provisorio || faltaIdentificar(t));
  return (
    <section className="cartao bloco">
      <h2>Para conferir</h2>
      {lista.length === 0
        ? <p className="secundario">Tudo certo neste período. Nada para identificar.</p>
        : (
          <>
            <p className="secundario">Pix e compras sem categoria, e o que foi lançado na hora e o Nubank ainda não confirmou.</p>
            <details className="passo-a-passo">
              <summary>Ver {lista.length === 1 ? '1 lançamento' : `${lista.length} lançamentos`}</summary>
              <ul className="conferir">
                {lista.map((t) => <Item key={t.id} transacao={t} categoria={categoriaDe[t.categoria]} aoAbrir={aoAbrir} />)}
              </ul>
            </details>
          </>
        )}
    </section>
  );
}
