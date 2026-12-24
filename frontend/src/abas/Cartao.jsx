import { useEffect, useRef, useState } from 'react';
import { ChevronDown } from 'lucide-react';
import { buscarItensDaFatura } from '../api.js';
import { IconeCategoria } from '../categorias.jsx';
import { dataEHora, diaCurto, mesComAno, mesCurto, nomeDoMes, reais, reaisCheios } from '../formato.js';
import Numero from '../partes/Numero.jsx';
import { Item } from '../partes/Lista.jsx';

const LINHAS = [
  ['PARCELA', 'parcelas', 'Parcelas'],
  ['COMPRA', 'compras', 'Gastos gerais'],
  ['VARIAVEL', 'variaveis', 'Compras variáveis'],
  ['PIX', 'pix', 'Pix no crédito'],
];
const MESES_PREVISTOS = 6;

/** Uma linha com total que abre para mostrar do que é feita. */
function Linha({ cor, titulo, total, aberta, aoAlternar, children }) {
  return (
    <li className="linha">
      <button className="linha-botao" aria-expanded={aberta} onClick={aoAlternar}>
        <span className="amostra" style={{ background: cor ? `var(--${cor})` : 'transparent' }} />
        <span className="linha-titulo">{titulo}</span>
        <strong className="numero">{reaisCheios(total)}</strong>
        <ChevronDown size={20} className="seta" aria-hidden="true" />
      </button>
      {aberta && children}
    </li>
  );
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

export default function Cartao({ painel, cartoes, categoriaDe, aoAbrir, aoFalhar }) {
  const [mes, setMes] = useState(painel.faturas[0]?.mes);
  const [aberta, setAberta] = useState('PARCELA');
  const [itens, setItens] = useState(null); // { mes, lista }
  const falhar = useRef(aoFalhar);
  falhar.current = aoFalhar;
  const fatura = painel.faturas.find((f) => f.mes === mes) ?? painel.faturas[0];
  const mesAtual = fatura?.mes;

  // painel muda depois de trocar uma categoria, então os itens são lidos de novo
  useEffect(() => {
    if (!mesAtual) return undefined;
    let valido = true;
    buscarItensDaFatura(mesAtual)
      .then((lista) => valido && setItens({ mes: mesAtual, lista }))
      .catch((e) => valido && falhar.current(e));
    return () => {
      valido = false;
    };
  }, [mesAtual, painel]);

  if (!fatura) {
    return (
      <>
        <header className="topo"><h1>Cartão</h1></header>
        <p className="nada">Nenhuma compra no cartão ainda. Importe a fatura na aba Banco.</p>
      </>
    );
  }

  const alternar = (grupo) => setAberta(aberta === grupo ? null : grupo);
  const doGrupo = (grupo) => itens?.mes === fatura.mes
    ? itens.lista.filter((i) => i.grupo === grupo).map((i) => i.transacao)
      .sort((a, b) => (grupo === 'PARCELA' ? a.valor - b.valor : 0))
    : null;
  const lista = (grupo) => {
    const transacoes = doGrupo(grupo);
    if (!transacoes) return <p className="linha-vazia">Carregando…</p>;
    if (transacoes.length === 0) return <p className="linha-vazia">Nada aqui nesta fatura.</p>;
    return (
      <ul className="linha-itens">
        {transacoes.map((t) => <Item key={t.id} transacao={t} categoria={categoriaDe[t.categoria]} aoAbrir={aoAbrir} naFatura />)}
      </ul>
    );
  };
  const positivos = LINHAS.map(([grupo, campo]) => [grupo, campo, Math.max(fatura[campo], 0)]);
  const soma = positivos.reduce((s, [, , v]) => s + v, 0);
  const bancoEm = cartoes.map((c) => c.atualizadoEm).filter(Boolean).sort()[0];
  const comLimite = cartoes.filter((c) => c.limite > 0 && c.disponivel !== null);

  return (
    <>
      <header className="topo"><h1>Cartão</h1></header>
      <div className="fichas deslizar" role="group" aria-label="Escolha a fatura">
        {painel.faturas.map((f) => (
          <button key={f.mes} className="ficha" aria-pressed={f.mes === fatura.mes} onClick={() => setMes(f.mes)}>
            {f.aberta ? 'Fatura aberta' : `${mesCurto(f.mes)} ${f.mes.slice(2, 4)}`}
          </button>
        ))}
      </div>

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
        {soma > 0 && (
          <div className="composicao">
            {positivos.filter(([, , v]) => v > 0).map(([grupo, campo, v]) => (
              <button key={grupo} style={{ flexGrow: v, background: `var(--${campo})` }} title={`${LINHAS.find(([g]) => g === grupo)[2]}: ${reais(v)}`}
                aria-label={`Abrir ${LINHAS.find(([g]) => g === grupo)[2]}`} data-fraca={aberta && aberta !== grupo ? '' : undefined}
                onClick={() => setAberta(grupo)} />
            ))}
          </div>
        )}
      </section>

      <ul className="cartao linhas">
        {LINHAS.map(([grupo, campo, titulo]) => (
          <Linha key={grupo} cor={campo} titulo={titulo} total={fatura[campo]} aberta={aberta === grupo}
            aoAlternar={() => alternar(grupo)}>{lista(grupo)}</Linha>
        ))}
        {Math.abs(fatura.ajustes) >= 1 && (
          <Linha titulo="Outros ajustes" total={fatura.ajustes} aberta={aberta === 'AJUSTE'} aoAlternar={() => alternar('AJUSTE')}>
            <p className="linha-vazia">
              Diferença entre o total que o banco informa e os lançamentos: juros, saldo da fatura anterior ou pagamento antecipado.
            </p>
          </Linha>
        )}
        {fatura.semDetalhe <= -1 && (
          <Linha titulo="Correção do banco" total={fatura.semDetalhe} aberta={aberta === 'SEM_DETALHE'} aoAlternar={() => alternar('SEM_DETALHE')}>
            <p className="linha-vazia">
              Há um lançamento feito na hora que o Nubank cancelou ou cobrou com outro valor. O total acima segue o banco. Procure o que
              está como &ldquo;aguardando banco&rdquo; e remova.
            </p>
          </Linha>
        )}
        {fatura.semDetalhe >= 1 && (
          <Linha titulo="Compras ainda sem detalhe" total={fatura.semDetalhe} aberta={aberta === 'SEM_DETALHE'} aoAlternar={() => alternar('SEM_DETALHE')}>
            <p className="linha-vazia">
              O Nubank já cobra este valor na fatura, mas ainda não enviou de qual compra é. Ele já está somado no total acima e, quando o detalhe chegar, a compra aparece em Gastos gerais.
            </p>
          </Linha>
        )}
        {!fatura.aberta && fatura.pago > 0 && (
          <Linha titulo="Pagamentos feitos" total={fatura.pago} aberta={aberta === 'PAGAMENTO'}
            aoAlternar={() => alternar('PAGAMENTO')}>{lista('PAGAMENTO')}</Linha>
        )}
      </ul>

      {fatura.aberta && bancoEm && (
        <p className="secundario conferencia">
          Total exato: <strong className="numero">{reais(fatura.total)}</strong>. Dados enviados pelo Nubank em {dataEHora(bancoEm)};
          depois disso, só aparece o que foi lançado na hora.
        </p>
      )}

      <div className="duas-colunas">
        {painel.parceladas.length > 0 && (
          <section>
            <h2>Parcelas depois desta fatura</h2>
            <p className="secundario">Faltam <strong className="numero">{reaisCheios(painel.restante)}</strong> no total.</p>
            <ul className="cartao">
              {painel.parceladas.map((c, i) => (
                <li key={i} className="item parcela">
                  <IconeCategoria codigo={c.categoria} />
                  <span className="item-texto">
                    <span className="categoria-linha">
                      <span className="item-titulo">{c.nome}</span>
                      <strong className="numero">{reaisCheios(c.restante)}</strong>
                    </span>
                    <span className="trilho" aria-hidden="true">
                      <span className="barra" style={{ width: `${(c.parcela / c.total) * 100}%` }} />
                    </span>
                    <span className="parcela-texto">
                      {c.parcela} de {c.total}. {c.faltam === 1 ? 'Falta 1' : `Faltam ${c.faltam}`} de {reais(c.valor)}
                    </span>
                  </span>
                </li>
              ))}
            </ul>
          </section>
        )}
        <div className="pilha">
          {painel.proximas.length > 0 && (
            <section>
              <h2>Já comprometido</h2>
              <p className="secundario">Só parcelas, sem compras novas.</p>
              <ul className="cartao valores">
                {painel.proximas.slice(0, MESES_PREVISTOS).map((p) => (
                  <li key={p.mes}><span>{mesComAno(p.mes)}</span><strong className="numero">{reaisCheios(p.total)}</strong></li>
                ))}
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
      </div>
    </>
  );
}
