import { ArrowDownLeft, Bike, CarFront, Landmark, Layers, RefreshCw, Send, Smartphone } from 'lucide-react';
import { dataEHora, diaCurto, nomeDoMes, proximoEnvio, reais, reaisCheios } from '../formato.js';
import Grafico from '../partes/Grafico.jsx';
import Meses from '../partes/Meses.jsx';
import Numero from '../partes/Numero.jsx';
import Quadro from '../partes/Quadro.jsx';

function comparar(resumo) {
  const anterior = resumo.historico.at(-2);
  if (!anterior || anterior.total <= 0) return null;
  const agora = resumo.historico.at(-1).total;
  const diferenca = agora - anterior.total;
  const base = `${resumo.totalDaFatura === null ? '' : 'a de '}${nomeDoMes(anterior.mes)}${resumo.aberta ? ' inteira' : ''}`;
  if (Math.abs(diferenca) < 1) return `Igual ${resumo.totalDaFatura === null ? 'a ' : ''}${base}.`;
  return `${reaisCheios(Math.abs(diferenca))} a ${diferenca < 0 ? 'menos' : 'mais'} que ${base}.`;
}

/** "Fecha em 13 de jan (faltam 21 dias). Vence em 20 de jan." */
function prazos(resumo) {
  if (resumo.totalDaFatura === null) return null;
  if (!resumo.aberta) return `Venceu em ${diaCurto(resumo.vencimento)}.`;
  const dias = Math.ceil((new Date(`${resumo.fim}T23:59:59`) - new Date()) / 86400000);
  const falta = dias > 1 ? ` (faltam ${dias} dias)` : dias === 1 ? ' (falta 1 dia)' : '';
  return `Junta compras até ${diaCurto(resumo.fim)}${falta}. Vence em ${diaCurto(resumo.vencimento)}.`;
}

const somar = (transacoes) => transacoes.reduce((soma, t) => soma + t.valor, 0);

export default function Inicio({ resumo, transacoes, categoriaDe, painel, aoEscolherMes, bancoEm, buscando, aoVerParcelas }) {
  const emFatura = resumo.totalDaFatura !== null;
  const fatura = emFatura ? painel.faturas.find((f) => f.mes === resumo.mes) : null;
  const naConta = -somar(transacoes.filter((t) => t.conta === 'CONTA_CORRENTE' && categoriaDe[t.categoria].tipo === 'GASTO'));
  const faturaPaga = somar(transacoes.filter((t) => t.conta === 'CARTAO_CREDITO' && t.categoria === 'PAGAMENTO_FATURA'));
  const pendente = painel.faturas.find((f) => !f.aberta);
  const comparacao = comparar(resumo);
  const acompanhado = (codigo) => resumo.acompanhados.find((a) => a.categoria === codigo);
  const media = (codigo) => {
    const valor = acompanhado(codigo)?.media;
    return valor ? `Média de ${reaisCheios(valor)} por mês` : null;
  };
  const assinaturas = resumo.categorias.find((c) => c.categoria === 'ASSINATURAS')?.total ?? 0;

  return (
    <>
      <section className="capa">
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
        <div className="capa-corpo">
          <div>
            <h1>
              {emFatura ? (resumo.aberta ? 'Fatura até agora' : 'Total da fatura') : 'Você gastou'}
              <Numero valor={emFatura ? resumo.totalDaFatura : resumo.gastos} className="capa-valor" />
            </h1>
            {emFatura && <p>{prazos(resumo)}</p>}
            {comparacao && <p>{comparacao}</p>}
          </div>
          <Grafico meses={resumo.historico} atual={resumo.mes} aoEscolher={aoEscolherMes} />
        </div>
      </section>

      {bancoEm && (
        <p className="secundario conferencia" role="status">
          {buscando ? 'Procurando novidades…' : (
            <>Compras até <strong>{dataEHora(bancoEm)}</strong>, o último envio do Nubank. {proximoEnvio(bancoEm)}</>
          )}
        </p>
      )}

      {pendente?.falta >= 1 && (
        <p className="alerta"><strong>Falta pagar <span className="numero">{reais(pendente.falta)}</span></strong> da fatura de {nomeDoMes(pendente.mes)}.</p>
      )}

      <h2 className="titulo-quadros">Principais gastos</h2>
      <div className="quadros quadros-3">
        <Quadro cor="comida" Icone={Bike} titulo="iFood e 99Food" valor={acompanhado('APPS_DE_COMIDA')?.total ?? 0} nota={media('APPS_DE_COMIDA')} />
        <Quadro cor="corridas" Icone={CarFront} titulo="Uber e 99" valor={acompanhado('CORRIDAS')?.total ?? 0} nota={media('CORRIDAS')} />
        <Quadro cor="conta" Icone={RefreshCw} titulo="Assinaturas" valor={assinaturas} />
        {fatura && <Quadro cor="parcelas" Icone={Layers} titulo="Parcelas" valor={fatura.parcelas} nota="Toque para ver quais são"
          aoAbrir={() => aoVerParcelas(fatura.mes)} />}
        {fatura && <Quadro cor="variaveis" Icone={Smartphone} titulo="Compras variáveis" valor={fatura.variaveis} nota="Pagas com Apple Pay" />}
      </div>

      <h2 className="titulo-quadros">Na sua conta</h2>
      <div className="quadros quadros-3">
        <Quadro cor="recebido" Icone={ArrowDownLeft} titulo="Recebeu" valor={resumo.entradas} />
        <Quadro cor="pix" Icone={Send} titulo="Pix enviado" valor={resumo.pixEnviado} />
        <Quadro cor="cartao" Icone={Landmark} titulo="Débito e boletos" valor={naConta}
          nota={faturaPaga > 0 ? `Pagou ${reaisCheios(faturaPaga)} de fatura` : null} />
      </div>
    </>
  );
}
