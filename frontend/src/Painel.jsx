import { useCallback, useEffect, useRef, useState } from 'react';
import { aplicarAosIguais, buscarResumo, buscarSincronizacao, buscarTransacoes, importar, mudarCategoria, NaoAutenticado, sincronizar } from './api.js';
import { dataEHora, mesComAno, nomeDoMes, reais, somarMes } from './formato.js';
import Historico from './Historico.jsx';
import Categorias from './Categorias.jsx';
import Lancamentos from './Lancamentos.jsx';

const plural = (n, um, varios) => `${n} ${n === 1 ? um : varios}`;

function descreverImportacao({ arquivo, novas, repetidas, erro }) {
  if (erro) return `${arquivo}: ${erro}`;
  if (novas === 0) return `${arquivo}: nada de novo, tudo já estava aqui.`;
  const jaExistiam = repetidas > 0 ? ` ${plural(repetidas, 'já estava aqui', 'já estavam aqui')}.` : '';
  return `${arquivo}: ${plural(novas, 'lançamento novo', 'lançamentos novos')}.${jaExistiam}`;
}

export default function Painel({ categorias, aoSair, aoExpirar }) {
  const [resumo, setResumo] = useState(null);
  const [transacoes, setTransacoes] = useState([]);
  const [filtro, setFiltro] = useState(null);
  const [aviso, setAviso] = useState(null); // { linhas, erro?, acao?: { texto, executar } }
  const [ocupado, setOcupado] = useState(false);
  const [sincronizacao, setSincronizacao] = useState(null); // { configurada, sucessoEm, vencida }
  const [buscando, setBuscando] = useState(false);
  const jaIniciou = useRef(false);
  const pedidoAtual = useRef(0);

  const tratar = useCallback((e) => {
    if (e instanceof NaoAutenticado) aoExpirar();
    else setAviso({ linhas: [e.message], erro: true });
  }, [aoExpirar]);

  const carregar = useCallback(async (mes) => {
    const pedido = ++pedidoAtual.current;
    try {
      const novoResumo = await buscarResumo(mes);
      const novasTransacoes = await buscarTransacoes(novoResumo.mes);
      if (pedido !== pedidoAtual.current) return; // a pessoa já foi para outro mês
      setResumo(novoResumo);
      setTransacoes(novasTransacoes);
    } catch (e) {
      tratar(e);
    }
  }, [tratar]);

  const buscarNoBanco = useCallback(async () => {
    setBuscando(true);
    try {
      const { novas } = await sincronizar();
      setAviso({ linhas: [novas === 0 ? 'Nada de novo no banco.' : `${plural(novas, 'lançamento novo', 'lançamentos novos')} do banco.`] });
      await carregar();
      setSincronizacao(await buscarSincronizacao());
    } catch (e) {
      tratar(e);
    } finally {
      setBuscando(false);
    }
  }, [carregar, tratar]);

  // Ao abrir, mostra o que já existe e, se a última busca for antiga, atualiza em seguida
  useEffect(() => {
    if (jaIniciou.current) return;
    jaIniciou.current = true;
    (async () => {
      await carregar();
      try {
        const situacao = await buscarSincronizacao();
        setSincronizacao(situacao);
        if (situacao.configurada && situacao.vencida) await buscarNoBanco();
      } catch (e) {
        tratar(e);
      }
    })();
  }, [carregar, buscarNoBanco, tratar]);

  const irPara = (mes) => {
    setFiltro(null);
    carregar(mes);
  };

  const enviarArquivos = async (arquivos) => {
    if (arquivos.length === 0) return;
    setOcupado(true);
    try {
      const resultados = await importar(arquivos);
      setAviso({ linhas: resultados.map(descreverImportacao), erro: resultados.some((r) => r.erro) });
      const meses = resultados.map((r) => r.ultimoMes).filter(Boolean).sort();
      if (meses.length > 0) irPara(meses.at(-1));
    } catch (e) {
      tratar(e);
    } finally {
      setOcupado(false);
    }
  };

  const trocarCategoria = async (transacao, codigo) => {
    const nome = categorias.find((c) => c.codigo === codigo).nome;
    try {
      const { iguais } = await mudarCategoria(transacao.id, codigo);
      await carregar(resumo.mes);
      setAviso({
        linhas: [`${transacao.descricao} agora é ${nome}.`],
        acao: {
          texto: iguais > 0
            ? `Mudar também ${plural(iguais, 'outro igual', 'outros iguais')} e os próximos`
            : 'Usar sempre esta categoria',
          executar: async () => {
            try {
              await aplicarAosIguais(transacao.id);
              await carregar(resumo.mes);
              setAviso({ linhas: [`Pronto. Os próximos já entram como ${nome}.`] });
            } catch (e) {
              tratar(e);
            }
          },
        },
      });
    } catch (e) {
      tratar(e);
    }
  };

  const botaoImportar = (
    <label className="botao importar" aria-disabled={ocupado}>
      {ocupado ? 'Importando…' : 'Importar extrato'}
      <input
        type="file"
        multiple
        accept=".ofx,.csv"
        disabled={ocupado}
        onChange={(e) => {
          enviarArquivos([...e.target.files]);
          e.target.value = '';
        }}
      />
    </label>
  );

  const estadoDoBanco = sincronizacao?.configurada && (
    <p className="banco">
      {buscando ? 'Buscando no banco…' : (
        <>
          {sincronizacao.sucessoEm ? `Atualizado em ${dataEHora(sincronizacao.sucessoEm)}.` : 'Ainda não atualizado.'}{' '}
          <button className="link" onClick={buscarNoBanco}>Atualizar agora</button>
        </>
      )}
    </p>
  );

  const avisoNaTela = aviso && (
    <div className={aviso.erro ? 'aviso aviso-erro' : 'aviso'} role="status">
      <div>
        {aviso.linhas.map((linha) => <p key={linha}>{linha}</p>)}
        {aviso.acao && <button className="link" onClick={aviso.acao.executar}>{aviso.acao.texto}</button>}
      </div>
      <button className="fechar" aria-label="Fechar aviso" onClick={() => setAviso(null)}>×</button>
    </div>
  );

  if (!resumo) return <main className="pagina">{avisoNaTela}</main>;

  if (!resumo.ultimoMes) {
    return (
      <main className="pagina vazio">
        <h1>Comece pelo extrato do seu banco</h1>
        <ol>
          <li>No app do Nubank, abra a conta, toque em Pedir extrato e exporte em OFX ou CSV.</li>
          <li>Exporte também a fatura do cartão. Sem ela, as compras no crédito não aparecem.</li>
          <li>Escolha os arquivos aqui. Pode ser mais de um de uma vez.</li>
        </ol>
        {botaoImportar}
        {estadoDoBanco}
        {avisoNaTela}
      </main>
    );
  }

  const nomeDoFiltro = filtro && categorias.find((c) => c.codigo === filtro).nome;
  const visiveis = filtro ? transacoes.filter((t) => t.categoria === filtro) : transacoes;
  const sobrou = resumo.entradas - resumo.gastos;

  return (
    <main className="pagina">
      <header className="topo">
        <nav className="meses" aria-label="Mês">
          <button aria-label="Mês anterior" disabled={resumo.mes <= resumo.primeiroMes}
            onClick={() => irPara(somarMes(resumo.mes, -1))}>‹</button>
          <span>{mesComAno(resumo.mes)}</span>
          <button aria-label="Próximo mês" disabled={resumo.mes >= resumo.ultimoMes}
            onClick={() => irPara(somarMes(resumo.mes, 1))}>›</button>
        </nav>
        {botaoImportar}
        <button className="link" onClick={aoSair}>Sair</button>
      </header>

      {estadoDoBanco}
      {avisoNaTela}

      <h1 className="frase">
        Em {nomeDoMes(resumo.mes)} você gastou {reais(resumo.gastos)}
        {resumo.entradas > 0 && <> e recebeu {reais(resumo.entradas)}</>}.
      </h1>
      {resumo.entradas > 0 && (
        <p className="saldo">
          {sobrou >= 0 ? `Sobraram ${reais(sobrou)}.` : `Faltaram ${reais(-sobrou)} para cobrir os gastos.`}
        </p>
      )}

      <div className="colunas">
        <div className="resumo">
          <Historico meses={resumo.historico} atual={resumo.mes} aoEscolher={irPara} />
          <Categorias gastos={resumo.categorias} categorias={categorias} filtro={filtro}
            aoFiltrar={(codigo) => setFiltro(codigo === filtro ? null : codigo)} />
        </div>
        <section>
          <div className="titulo-lista">
            <h2>{nomeDoFiltro ?? 'Lançamentos'}</h2>
            {filtro && <button className="link" onClick={() => setFiltro(null)}>Ver todos</button>}
          </div>
          <Lancamentos transacoes={visiveis} categorias={categorias} aoTrocar={trocarCategoria} />
        </section>
      </div>
    </main>
  );
}
