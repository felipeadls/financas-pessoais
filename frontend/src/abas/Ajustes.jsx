import { LogOut, RefreshCw } from 'lucide-react';
import { dataEHora, proximoEnvio } from '../formato.js';
import Conferir from '../partes/Conferir.jsx';
import Iphone from '../partes/Iphone.jsx';
import Importar from '../partes/Importar.jsx';

export default function Ajustes({ sincronizacao, buscando, aoBuscar, importando, aoEnviar, aoSair, aoFalhar, transacoes, categoriaDe, aoAbrir }) {
  return (
    <>
      <header className="topo"><h1>Ajustes</h1></header>
      <div className="blocos">
        <Conferir transacoes={transacoes} categoriaDe={categoriaDe} aoAbrir={aoAbrir} />
        {sincronizacao?.configurada && (
          <section className="cartao bloco">
            <h2>Atualização automática</h2>
            <p>
              {sincronizacao.sucessoEm
                ? `O app procurou novidades em ${dataEHora(sincronizacao.sucessoEm)}.`
                : 'Ainda não houve uma atualização completa.'}
            </p>
            {sincronizacao.bancoEm && (
              <p>
                Último envio do Nubank: <strong>{dataEHora(sincronizacao.bancoEm)}</strong>. {proximoEnvio(sincronizacao.bancoEm)}
              </p>
            )}
            <p className="secundario">
              O Nubank envia os dados uma vez por dia ao Meu Pluggy, e o app lê de lá. O botão abaixo só traz o que já foi enviado.
            </p>
            <button className="botao" disabled={buscando} onClick={aoBuscar}>
              <RefreshCw size={18} className={buscando ? 'girando' : ''} aria-hidden="true" />
              {buscando ? 'Buscando…' : 'Procurar novidades'}
            </button>
          </section>
        )}
        <Iphone aoFalhar={aoFalhar} />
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
          <p className="secundario">Para trocar a categoria de um Pix, use Para conferir, no alto desta tela.</p>
        </section>
        <button className="link sair" onClick={aoSair}><LogOut size={18} aria-hidden="true" /> Sair</button>
      </div>
    </>
  );
}
