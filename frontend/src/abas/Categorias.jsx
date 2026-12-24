import Meses from '../partes/Meses.jsx';
import Numero from '../partes/Numero.jsx';
import Totais from '../partes/Totais.jsx';

/** Tudo o que foi gasto no período, no cartão e na conta, por categoria. */
export default function Categorias({ resumo, categoriaDe, aoEscolherMes }) {
  return (
    <>
      <header className="topo">
        <h1>Categorias</h1>
        <Meses resumo={resumo} aoEscolher={aoEscolherMes} />
      </header>
      {resumo.categorias.length === 0
        ? <p className="nada">Nenhum gasto neste período.</p>
        : (
          <>
            <p className="total-da-aba"><Numero valor={resumo.gastos} /> em gastos no cartão e na conta</p>
            <Totais linhas={resumo.categorias.map(({ categoria, total }) => ({
              codigo: categoria, nome: categoriaDe[categoria].nome, total,
            }))} />
          </>
        )}
    </>
  );
}
