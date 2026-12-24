import { useEffect, useState } from 'react';
import { Check, Copy } from 'lucide-react';
import { buscarIphone, criarChaveDoIphone, desligarIphone } from '../api.js';
import { dataEHora } from '../formato.js';

function Copiar({ rotulo, texto }) {
  const [copiado, setCopiado] = useState(false);
  const copiar = async () => {
    try {
      await navigator.clipboard.writeText(texto);
      setCopiado(true);
      setTimeout(() => setCopiado(false), 2500);
    } catch {
      setCopiado(false); // sem permissão, ainda dá para selecionar o texto
    }
  };
  return (
    <div className="copiar">
      <code>{texto}</code>
      <button type="button" className="botao" onClick={copiar}>
        {copiado ? <Check size={18} aria-hidden="true" /> : <Copy size={18} aria-hidden="true" />}
        {copiado ? 'Copiado' : `Copiar ${rotulo}`}
      </button>
    </div>
  );
}

/** Liga o app à automação da Carteira do iPhone. */
export default function Iphone({ aoFalhar }) {
  const [situacao, setSituacao] = useState(null);
  const [chave, setChave] = useState(null); // só existe logo depois de criada
  const [confirmando, setConfirmando] = useState(null); // 'nova' | 'desligar'
  const [ocupado, setOcupado] = useState(false);

  useEffect(() => {
    buscarIphone().then(setSituacao).catch(aoFalhar);
  }, [aoFalhar]);

  const executar = async (acao) => {
    setOcupado(true);
    try {
      await acao();
      setSituacao(await buscarIphone());
    } catch (e) {
      aoFalhar(e);
    } finally {
      setOcupado(false);
      setConfirmando(null);
    }
  };
  const criar = () => executar(async () => setChave((await criarChaveDoIphone()).chave));
  const desligar = () => executar(async () => {
    await desligarIphone();
    setChave(null);
  });

  if (!situacao) return null;
  return (
    <section className="cartao bloco">
      <h2>Apple Pay na hora</h2>
      {!situacao.ligado && (
        <>
          <p className="secundario">
            Pague com o iPhone e a compra aparece aqui em segundos. Abra esta página no próprio iPhone para configurar.
          </p>
          <button className="botao" disabled={ocupado} onClick={criar}>Configurar</button>
        </>
      )}
      {situacao.ligado && (
        <p role="status">
          {situacao.usadaEm
            ? <>Funcionando. Última compra recebida em <strong>{dataEHora(situacao.usadaEm)}</strong>.</>
            : 'Esperando a primeira compra com Apple Pay.'}
        </p>
      )}
      {chave && (
        <>
          <p><strong>Copie a chave e cole nas Notas por enquanto:</strong> ela não aparece de novo depois que você sair desta tela.</p>
          <Copiar rotulo="chave" texto={chave} />
        </>
      )}
      {situacao.ligado && (
        <details className="passo-a-passo" open={!situacao.usadaEm}>
          <summary>Passo a passo no iPhone</summary>
          <Copiar rotulo="endereço" texto={`${window.location.origin}/api/celular/compras`} />
          <ol className="passos">
            <li>Abra o app <strong>Atalhos</strong>, toque em <strong>Automação</strong> e no <strong>+</strong>.</li>
            <li>Escolha <strong>Carteira</strong>. No iOS 17 e 18, o nome é <strong>Transação</strong>.</li>
            <li>Deixe marcado só o cartão do Nubank, escolha <strong>Executar Imediatamente</strong> e toque em <strong>Seguinte</strong>.</li>
            <li>Toque em <strong>Nova Automação em Branco</strong> e adicione a ação <strong>Obter Conteúdo de URL</strong>.</li>
            <li>No campo <strong>URL</strong>, cole o endereço copiado aqui.</li>
            <li>Toque na seta da ação. Em <strong>Método</strong>, escolha <strong>POST</strong>. Em <strong>Corpo do Pedido</strong>, <strong>JSON</strong>.</li>
            <li>
              Adicione três campos do tipo <strong>Texto</strong>, com estes nomes em minúsculas:
              <ul>
                <li><code>chave</code>: cole a chave. Se a perdeu, crie outra no fim desta seção.</li>
                <li><code>valor</code>: insira a variável <strong>Entrada do Atalho</strong>, toque nela e escolha <strong>Valor</strong>.</li>
                <li><code>loja</code>: insira <strong>Entrada do Atalho</strong>, toque nela e escolha <strong>Comerciante</strong>.</li>
              </ul>
            </li>
            <li>Toque em <strong>OK</strong> e apague a chave das Notas. A próxima compra com Apple Pay já entra sozinha.</li>
          </ol>
        </details>
      )}
      {situacao.ligado && (
        <div className="acoes">
          <button className="link" disabled={ocupado} onClick={() => (confirmando === 'nova' ? criar() : setConfirmando('nova'))}>
            {confirmando === 'nova' ? 'A chave atual vai parar. Toque para confirmar' : 'Criar outra chave'}
          </button>
          <button className="link" disabled={ocupado} onClick={() => (confirmando === 'desligar' ? desligar() : setConfirmando('desligar'))}>
            {confirmando === 'desligar' ? 'Toque de novo para desligar' : 'Desligar'}
          </button>
        </div>
      )}
    </section>
  );
}
