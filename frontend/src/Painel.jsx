import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { ChartNoAxesColumn, CreditCard, Eye, EyeOff, House, Landmark, List, Plus, X } from 'lucide-react';
import {
  buscarCartoes, buscarFaturas, buscarResumo, buscarSincronizacao, buscarTransacoes, importar, NaoAutenticado, sincronizar,
} from './api.js';
import { dataEHora } from './formato.js';
import Inicio from './abas/Inicio.jsx';
import Lancamentos from './abas/Lancamentos.jsx';
import Cartao from './abas/Cartao.jsx';
import Categorias from './abas/Categorias.jsx';
import Banco from './abas/Banco.jsx';
import Lancar from './partes/Lancar.jsx';
import Detalhe from './partes/Detalhe.jsx';
import Importar from './partes/Importar.jsx';

const ABAS = [
  ['inicio', 'Início', House],
  ['lancamentos', 'Lançamentos', List],
  ['cartao', 'Cartão', CreditCard],
  ['categorias', 'Categorias', ChartNoAxesColumn],
  ['banco', 'Banco', Landmark],
];

const OCULTO = 'valores-ocultos';

const lerOculto = () => {
  try {
    return localStorage.getItem(OCULTO) === 'true';
  } catch {
    return false;
  }
};

const abaDoEndereco = () => {
  const aba = window.location.hash.slice(1);
  return ABAS.some(([codigo]) => codigo === aba) ? aba : 'inicio';
};

const plural = (n, um, varios) => `${n} ${n === 1 ? um : varios}`;

function descreverImportacao({ arquivo, novas, repetidas, erro }) {
  if (erro) return `${arquivo}: ${erro}`;
  if (novas === 0) return `${arquivo}: nada de novo, tudo já estava aqui.`;
  const jaExistiam = repetidas > 0 ? ` ${plural(repetidas, 'já estava aqui', 'já estavam aqui')}.` : '';
  return `${arquivo}: ${plural(novas, 'lançamento novo', 'lançamentos novos')}.${jaExistiam}`;
}

export default function Painel({ categorias, aoSair, aoExpirar }) {
  const [aba, setAba] = useState(abaDoEndereco);
  const [resumo, setResumo] = useState(null);
  const [transacoes, setTransacoes] = useState([]);
  const [cartoes, setCartoes] = useState([]);
  const [painel, setPainel] = useState(null); // faturas do cartão
  const [filtro, setFiltro] = useState({});
  const [oculto, setOculto] = useState(lerOculto);
  const [lancando, setLancando] = useState(false);
  const [aberto, setAberto] = useState(null);
  const [aviso, setAviso] = useState(null); // { linhas, erro? }
  const [importando, setImportando] = useState(false);
  const [carregando, setCarregando] = useState(true);
  const [sincronizacao, setSincronizacao] = useState(null); // { configurada, sucessoEm, vencida }
  const [buscando, setBuscando] = useState(false);
  const jaIniciou = useRef(false);
  const pedidoAtual = useRef(0);
  const categoriaDe = useMemo(() => Object.fromEntries(categorias.map((c) => [c.codigo, c])), [categorias]);

  // A aba fica no endereço, então o botão Voltar do navegador funciona
  useEffect(() => {
    const trocar = () => {
      setAba(abaDoEndereco());
      window.scrollTo(0, 0);
    };
    window.addEventListener('hashchange', trocar);
    return () => window.removeEventListener('hashchange', trocar);
  }, []);

  useEffect(() => {
    if (!aviso || aviso.erro) return undefined;
    const espera = setTimeout(() => setAviso(null), 7000);
    return () => clearTimeout(espera);
  }, [aviso]);

  const alternarOculto = () => {
    setOculto(!oculto);
    try {
      localStorage.setItem(OCULTO, String(!oculto));
    } catch {
      // Sem armazenamento, a escolha vale só até recarregar
    }
  };

  const irPara = (destino, novoFiltro = {}) => {
    setFiltro(novoFiltro);
    window.location.hash = destino;
  };

  const tratar = useCallback((e) => {
    if (e instanceof NaoAutenticado) aoExpirar();
    else setAviso({ linhas: [e.message], erro: true });
  }, [aoExpirar]);

  const carregar = useCallback(async (mes) => {
    const pedido = ++pedidoAtual.current;
    setCarregando(true);
    try {
      const novoResumo = await buscarResumo(mes);
      const [novasTransacoes, novosCartoes, novoPainel] = await Promise.all([
        buscarTransacoes(novoResumo.mes), buscarCartoes(), buscarFaturas(),
      ]);
      if (pedido !== pedidoAtual.current) return; // a pessoa já foi para outro mês
      setResumo(novoResumo);
      setTransacoes(novasTransacoes);
      setCartoes(novosCartoes);
      setPainel(novoPainel);
    } catch (e) {
      tratar(e);
    } finally {
      if (pedido === pedidoAtual.current) setCarregando(false);
    }
  }, [tratar]);

  // pedido: a pessoa tocou no botão, então também merece saber quando não há novidade
  const buscarNoBanco = useCallback(async (pedido = false) => {
    setBuscando(true);
    try {
      const { novas } = await sincronizar();
      await carregar();
      const situacao = await buscarSincronizacao();
      setSincronizacao(situacao);
      if (novas > 0) setAviso({ linhas: [`${plural(novas, 'lançamento novo', 'lançamentos novos')} do banco.`] });
      else if (pedido) setAviso({ linhas: [`Nada novo. ${situacao.bancoEm ? `O último envio do Nubank foi em ${dataEHora(situacao.bancoEm)}.` : ''}`] });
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

  const enviarArquivos = async (arquivos) => {
    if (arquivos.length === 0) return;
    setImportando(true);
    try {
      const resultados = await importar(arquivos);
      setAviso({ linhas: resultados.map(descreverImportacao), erro: resultados.some((r) => r.erro) });
      const meses = resultados.map((r) => r.ultimoMes).filter(Boolean).sort();
      if (meses.length > 0) await carregar(meses.at(-1));
    } catch (e) {
      tratar(e);
    } finally {
      setImportando(false);
    }
  };

  const avisoNaTela = (
    <div className="avisos" role="status">
      {aviso && (
        <div className={aviso.erro ? 'aviso aviso-erro' : 'aviso'}>
          <div>{aviso.linhas.map((linha) => <p key={linha}>{linha}</p>)}</div>
          <button className="redondo" aria-label="Fechar aviso" onClick={() => setAviso(null)}><X size={20} /></button>
        </div>
      )}
    </div>
  );

  if (!resumo) {
    return (
      <main className="centro">
        {carregando
          ? <p className="secundario">Carregando seus lançamentos…</p>
          : <button className="botao" onClick={() => carregar()}>Tentar de novo</button>}
        {avisoNaTela}
      </main>
    );
  }

  if (!resumo.ultimoMes) {
    return (
      <main className="vazio">
        <h1>{buscando ? 'Buscando seus lançamentos no banco' : 'Comece pelo extrato do seu banco'}</h1>
        {buscando ? <p className="secundario">A primeira busca traz os últimos 12 meses e pode levar um minuto.</p> : (
          <>
            <ol>
              <li>No app do Nubank, abra a conta, toque em Pedir extrato e exporte em OFX ou CSV.</li>
              <li>Exporte também a fatura do cartão. Sem ela, as compras no crédito não aparecem.</li>
              <li>Escolha os arquivos aqui. Pode ser mais de um de uma vez.</li>
            </ol>
            <Importar ocupado={importando} aoEnviar={enviarArquivos} />
            {sincronizacao?.configurada && <button className="link" onClick={() => buscarNoBanco(true)}>Buscar no banco</button>}
          </>
        )}
        {avisoNaTela}
      </main>
    );
  }

  const comuns = { painel, resumo, transacoes, categoriaDe, aoEscolherMes: carregar, aoAbrir: setAberto, aoIr: irPara };

  return (
    <div className="app" data-oculto={oculto ? '' : undefined}>
      <nav className="abas" aria-label="Seções">
        {ABAS.map(([codigo, nome, Icone]) => (
          <a key={codigo} href={`#${codigo}`} aria-current={aba === codigo ? 'page' : undefined}
            onClick={() => setFiltro({})}>
            <Icone size={24} aria-hidden="true" />
            {nome}
          </a>
        ))}
      </nav>
      <button className="olho redondo" aria-pressed={oculto} aria-label="Esconder valores" title={oculto ? 'Mostrar valores' : 'Esconder valores'}
        onClick={alternarOculto}>{oculto ? <EyeOff size={22} /> : <Eye size={22} />}</button>

      <main className={`conteudo aba-${aba}`} aria-busy={carregando}>
        {aba === 'inicio' && <Inicio {...comuns} bancoEm={sincronizacao?.bancoEm} buscando={buscando} />}
        {aba === 'lancamentos' && <Lancamentos {...comuns} filtro={filtro} aoFiltrar={setFiltro} />}
        {aba === 'cartao' && <Cartao {...comuns} cartoes={cartoes} aoFalhar={tratar} />}
        {aba === 'categorias' && <Categorias {...comuns} />}
        {aba === 'banco' && (
          <Banco sincronizacao={sincronizacao} buscando={buscando} aoBuscar={() => buscarNoBanco(true)}
            importando={importando} aoEnviar={enviarArquivos} aoSair={aoSair} aoFalhar={tratar} />
        )}
      </main>

      <button className="lancar-botao" onClick={() => setLancando(true)}><Plus size={22} aria-hidden="true" /> Lançar</button>
      {lancando && (
        <Lancar aoLancar={async () => { await carregar(); setAviso({ linhas: ['Gasto lançado.'] }); }} aoFechar={() => setLancando(false)} />
      )}
      {avisoNaTela}
      {aberto && (
        <Detalhe key={aberto.id} transacao={aberto} categorias={categorias} aoFalhar={tratar}
          aoMudar={() => carregar(resumo.mes)} aoFechar={() => setAberto(null)} />
      )}
    </div>
  );
}
