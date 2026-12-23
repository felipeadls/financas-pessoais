import { LogOut, RefreshCw } from 'lucide-react';
import { dataEHora } from '../formato.js';
import Importar from '../partes/Importar.jsx';

export default function Banco({ sincronizacao, buscando, aoBuscar, importando, aoEnviar, aoSair }) {
  return (
    <>
      <header className="topo"><h1>Banco</h1></header>
      <div className="blocos">
        {sincronizacao?.configurada && (
          <section className="cartao bloco">
            <h2>Atualização automática</h2>
            <p>
              {sincronizacao.sucessoEm
                ? `Última atualização em ${dataEHora(sincronizacao.sucessoEm)}.`
                : 'Ainda não houve uma atualização completa.'}
            </p>
            <p className="secundario">
              O app busca uma vez por dia. Compras novas aparecem depois que o banco confirma, o que pode levar um dia ou mais.
            </p>
            <button className="botao" disabled={buscando} onClick={aoBuscar}>
              <RefreshCw size={18} className={buscando ? 'girando' : ''} aria-hidden="true" />
              {buscando ? 'Buscando…' : 'Atualizar agora'}
            </button>
          </section>
        )}
        <section className="cartao bloco">
          <h2>Importar um arquivo</h2>
          <p className="secundario">
            Extrato da conta ou fatura do cartão, em OFX ou CSV. O que já estiver aqui não entra de novo.
          </p>
          <Importar ocupado={importando} aoEnviar={aoEnviar} />
        </section>
        <section className="cartao bloco">
          <h2>O que não conta como gasto</h2>
          <ul className="explicacao">
            <li><strong>Entre minhas contas:</strong> o dinheiro só mudou de lugar.</li>
            <li><strong>Investimentos:</strong> continua sendo seu.</li>
            <li><strong>Pix:</strong> aparece com um total próprio, separado dos gastos.</li>
            <li><strong>Pagamento de fatura e fatura parcelada:</strong> aparecem no Cartão, mas as compras delas já foram contadas uma a uma.</li>
          </ul>
          <p className="secundario">Se algo estiver no lugar errado, toque no lançamento e troque a categoria.</p>
        </section>
        <button className="link sair" onClick={aoSair}><LogOut size={18} aria-hidden="true" /> Sair</button>
      </div>
    </>
  );
}
