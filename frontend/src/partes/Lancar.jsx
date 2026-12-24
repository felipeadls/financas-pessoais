import { useEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { lancar } from '../api.js';

const MEIOS = [
  ['CARTAO', 'Cartão de crédito', 'Onde foi', 'Ex.: Mercado Livre'],
  ['PIX', 'Pix', 'Para quem', 'Ex.: João'],
  ['DEBITO', 'Débito', 'Onde foi', 'Ex.: padaria'],
];

/** Lança um gasto na hora, sem esperar o envio diário do banco. */
export default function Lancar({ aoLancar, aoFechar }) {
  const janela = useRef(null);
  const [valor, setValor] = useState('');
  const [nome, setNome] = useState('');
  const [meio, setMeio] = useState('CARTAO');
  const [erro, setErro] = useState('');
  const [ocupado, setOcupado] = useState(false);
  const [, , rotulo, exemplo] = MEIOS.find(([codigo]) => codigo === meio);

  useEffect(() => {
    janela.current.showModal();
  }, []);

  const enviar = async (e) => {
    e.preventDefault();
    setOcupado(true);
    setErro('');
    try {
      await lancar({ valor, nome, meio });
      await aoLancar();
      janela.current?.close();
    } catch (falha) {
      setErro(falha.message);
      setOcupado(false);
    }
  };

  return (
    <dialog ref={janela} className="detalhe" aria-labelledby="titulo-lancar" onClose={aoFechar}
      onClick={(e) => e.target === janela.current && janela.current.close()}>
      <form className="detalhe-corpo lancar" onSubmit={enviar}>
        <header>
          <h2 id="titulo-lancar">Lançar gasto</h2>
          <button type="button" className="redondo" aria-label="Fechar" onClick={() => janela.current.close()}><X size={22} /></button>
        </header>
        <label>
          Valor em reais
          <input className="lancar-valor" inputMode="decimal" autoFocus required value={valor} placeholder="0,00"
            onChange={(e) => setValor(e.target.value)} />
        </label>
        <div className="fichas" role="group" aria-label="Como você pagou">
          {MEIOS.map(([codigo, texto]) => (
            <button key={codigo} type="button" className="ficha" aria-pressed={meio === codigo} onClick={() => setMeio(codigo)}>{texto}</button>
          ))}
        </div>
        <label>
          {rotulo}
          <input required maxLength={120} value={nome} placeholder={exemplo} onChange={(e) => setNome(e.target.value)} />
        </label>
        {erro && <p className="erro" role="alert">{erro}</p>}
        <button className="botao" disabled={ocupado}>{ocupado ? 'Lançando…' : 'Lançar'}</button>
        <p className="secundario">Em compra parcelada, informe o valor total. Quando o Nubank enviar o gasto, ele substitui este.</p>
      </form>
    </dialog>
  );
}
