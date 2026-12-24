import { useState } from 'react';
import { Search, X } from 'lucide-react';
import { faltaIdentificar, reais, semAcento } from '../formato.js';
import Meses from '../partes/Meses.jsx';
import { ListaPorDia } from '../partes/Lista.jsx';

const ONDE = [
  ['CARTAO_CREDITO', 'Cartão'],
  ['CONTA_CORRENTE', 'Conta'],
];

const TIPOS = [
  ['GASTO', 'Gastos'],
  ['TRANSFERENCIA', 'Pix'],
  ['ENTRADA', 'Entradas'],
  ['FORA_DO_TOTAL', 'Faturas e outros'],
];

/** filtro: { categoria?, tipo?, onde?, identificar?, variavel? } */
export default function Lancamentos({ resumo, transacoes, categoriaDe, filtro, aoFiltrar, aoEscolherMes, aoAbrir }) {
  const [busca, setBusca] = useState('');
  const { categoria, tipo, onde, identificar, variavel } = filtro;

  const procurado = semAcento(busca.trim());
  const semIdentificacao = transacoes.filter(faltaIdentificar).length;
  const visiveis = transacoes.filter((t) =>
    (!categoria || t.categoria === categoria)
    && (!identificar || faltaIdentificar(t))
    && (!variavel || t.variavel)
    && (!onde || t.conta === onde)
    && (!tipo || categoriaDe[t.categoria].tipo === tipo)
    && semAcento(`${t.descricao} ${t.anotacao ?? ''} ${t.pessoa ?? ''} ${t.fonte ?? ''} ${categoriaDe[t.categoria].nome}`).includes(procurado));
  const filtrando = Boolean(categoria || tipo || onde || identificar || variavel || procurado);
  // Pagamento de fatura e afins ficam fora da soma, a não ser quando são tudo o que está na lista
  const queContam = visiveis.filter((t) => categoriaDe[t.categoria].tipo !== 'FORA_DO_TOTAL');
  const total = (queContam.length > 0 ? queContam : visiveis).reduce((soma, t) => soma + t.valor, 0);

  const alternar = (campo, valor) => aoFiltrar({ ...filtro, [campo]: filtro[campo] === valor ? undefined : valor });
  const limpar = () => {
    setBusca('');
    aoFiltrar({});
  };

  return (
    <>
      <header className="topo">
        <h1>Lançamentos</h1>
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
      </header>

      <div className="filtros">
        <label className="busca">
          <Search size={20} aria-hidden="true" />
          <input type="search" placeholder="Buscar por nome ou categoria" aria-label="Buscar lançamentos"
            value={busca} onChange={(e) => setBusca(e.target.value)} />
        </label>
        <div className="fichas deslizar" role="group" aria-label="Filtros">
          {categoria && (
            <button className="ficha" aria-pressed="true" aria-label={`Remover filtro ${categoriaDe[categoria].nome}`}
              onClick={() => alternar('categoria', categoria)}>{categoriaDe[categoria].nome} <X size={16} aria-hidden="true" /></button>
          )}
          {(semIdentificacao > 0 || identificar) && (
            <button className="ficha" aria-pressed={Boolean(identificar)}
              onClick={() => alternar('identificar', true)}>Identificar ({semIdentificacao})</button>
          )}
          <button className="ficha" aria-pressed={Boolean(variavel)} onClick={() => alternar('variavel', true)}>Variáveis</button>
          {ONDE.map(([codigo, nome]) => (
            <button key={codigo} className="ficha" aria-pressed={onde === codigo} onClick={() => alternar('onde', codigo)}>{nome}</button>
          ))}
          {TIPOS.map(([codigo, nome]) => (
            <button key={codigo} className="ficha" aria-pressed={tipo === codigo} onClick={() => alternar('tipo', codigo)}>{nome}</button>
          ))}
        </div>
      </div>

      {filtrando && visiveis.length > 0 && (
        <p className="secundario" role="status">
          <strong className="numero">{reais(Math.abs(total))}</strong> em {visiveis.length} {visiveis.length === 1 ? 'lançamento' : 'lançamentos'}.{' '}
          <button className="link" onClick={limpar}>Limpar filtros</button>
        </p>
      )}
      {visiveis.length > 0
        ? <ListaPorDia transacoes={visiveis} categoriaDe={categoriaDe} aoAbrir={aoAbrir} />
        : (
          <div className="nada">
            <p>{identificar && semIdentificacao === 0 ? 'Tudo identificado neste período.' : filtrando ? 'Nenhum lançamento deste período combina com o filtro.' : 'Nenhum lançamento neste período.'}</p>
            {filtrando && <button className="botao" onClick={limpar}>Limpar filtros</button>}
          </div>
        )}
    </>
  );
}
