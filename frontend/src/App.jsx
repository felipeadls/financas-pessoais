import { useCallback, useEffect, useState } from 'react';
import { buscarCategorias, NaoAutenticado, sair } from './api.js';
import Login from './Login.jsx';
import Painel from './Painel.jsx';

export default function App() {
  const [categorias, setCategorias] = useState(null);
  const [situacao, setSituacao] = useState('carregando'); // carregando | login | painel | erro
  const [erro, setErro] = useState('');

  const abrir = useCallback(async () => {
    try {
      setCategorias(await buscarCategorias());
      setSituacao('painel');
    } catch (e) {
      setErro(e.message);
      setSituacao(e instanceof NaoAutenticado ? 'login' : 'erro');
    }
  }, []);

  useEffect(() => {
    abrir();
  }, [abrir]);

  const encerrar = async () => {
    await sair().catch(() => {});
    setSituacao('login');
  };

  if (situacao === 'carregando') return null;
  if (situacao === 'login') return <Login aoEntrar={abrir} />;
  if (situacao === 'erro') {
    return (
      <main className="centro">
        <p role="alert">{erro}</p>
        <button className="botao" onClick={abrir}>Tentar de novo</button>
      </main>
    );
  }
  return <Painel categorias={categorias} aoSair={encerrar} aoExpirar={() => setSituacao('login')} />;
}
