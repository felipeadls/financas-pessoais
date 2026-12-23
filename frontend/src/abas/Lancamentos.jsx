import { useState } from 'react';
import { Search, X } from 'lucide-react';
import { reais, semAcento } from '../formato.js';
import Meses from '../partes/Meses.jsx';
import { ListaPorDia } from '../partes/Lista.jsx';

const ONDE = [
  ['CARTAO_CREDITO', 'Cartão'],
  ['CONTA_CORRENTE', 'Conta'],
];

const TIPOS = [
  [null, 'Todos'],
  ['GASTO', 'Gastos'],
  ['ENTRADA', 'Entradas'],
  ['FORA_DO_TOTAL', 'Não contam'],
];

export default function Lancamentos({ resumo, transacoes, categoriaDe, filtro, aoFiltrar, aoEscolherMes, aoAbrir }) {
  const [busca, setBusca] = useState('');
  const [tipo, setTipo] = useState(null);
  const [onde, setOnde] = useState(null);

  const procurado = semAcento(busca.trim());
  const visiveis = transacoes.filter((t) =>
    (!filtro || t.categoria === filtro)
    && (!onde || t.conta === onde)
    && (!tipo || categoriaDe[t.categoria].tipo === tipo)
    && semAcento(`${t.descricao} ${categoriaDe[t.categoria].nome}`).includes(procurado));
  const filtrando = Boolean(filtro || tipo || onde || procurado);
  // Pagamento de fatura e afins ficam fora da soma, a não ser quando são tudo o que está na lista
  const queContam = visiveis.filter((t) => categoriaDe[t.categoria].tipo !== 'FORA_DO_TOTAL');
  const total = (queContam.length > 0 ? queContam : visiveis).reduce((soma, t) => soma + t.valor, 0);

  const limpar = () => {
    setBusca('');
    setTipo(null);
    setOnde(null);
    aoFiltrar(null);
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
        <div className="fichas" role="group" aria-label="Tipo de lançamento">
          {TIPOS.map(([codigo, nome]) => (
            <button key={nome} className="ficha" aria-pressed={tipo === codigo} onClick={() => setTipo(codigo)}>{nome}</button>
          ))}
        </div>
        <div className="fichas" role="group" aria-label="Cartão ou conta">
          {ONDE.map(([codigo, nome]) => (
            <button key={codigo} className="ficha" aria-pressed={onde === codigo}
              onClick={() => setOnde(onde === codigo ? null : codigo)}>{nome}</button>
          ))}
          {filtro && (
            <button className="ficha" aria-pressed="true" aria-label={`Remover filtro ${categoriaDe[filtro].nome}`}
              onClick={() => aoFiltrar(null)}>{categoriaDe[filtro].nome} <X size={16} aria-hidden="true" /></button>
          )}
        </div>
      </div>

      {filtrando && visiveis.length > 0 && (
        <p className="secundario" role="status">
          {visiveis.length} {visiveis.length === 1 ? 'lançamento' : 'lançamentos'}, somando {reais(total)}.{' '}
          <button className="link" onClick={limpar}>Limpar filtros</button>
        </p>
      )}
      {visiveis.length > 0
        ? <ListaPorDia transacoes={visiveis} categoriaDe={categoriaDe} aoAbrir={aoAbrir} />
        : (
          <div className="nada">
            <p>{filtrando ? 'Nenhum lançamento deste mês combina com o filtro.' : 'Nenhum lançamento neste mês.'}</p>
            {filtrando && <button className="botao" onClick={limpar}>Limpar filtros</button>}
          </div>
        )}
    </>
  );
}
