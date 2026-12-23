import { useEffect, useState } from 'react';
import { buscarSituacaoDoCadastro, cadastrar, entrar } from './api.js';

/** No primeiro acesso, cria o dono do sistema. Depois disso, só entra. */
export default function Login({ aoEntrar }) {
  const [primeiroAcesso, setPrimeiroAcesso] = useState(null);
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  useEffect(() => {
    buscarSituacaoDoCadastro()
      .then(({ aberto }) => setPrimeiroAcesso(aberto))
      .catch((e) => {
        setErro(e.message);
        setPrimeiroAcesso(false);
      });
  }, []);

  if (primeiroAcesso === null) return null;

  const enviar = async (evento) => {
    evento.preventDefault();
    const dados = new FormData(evento.currentTarget);
    const email = dados.get('email');
    const senha = dados.get('senha');
    if (primeiroAcesso && senha !== dados.get('confirmacao')) {
      setErro('As duas senhas estão diferentes.');
      return;
    }
    setEnviando(true);
    setErro('');
    try {
      if (primeiroAcesso) {
        await cadastrar(email, senha);
        setPrimeiroAcesso(false);
      }
      await entrar(email, senha);
      await aoEntrar();
    } catch (e) {
      setErro(e.message);
      setEnviando(false);
    }
  };

  return (
    <main className="centro">
      <form className="login" onSubmit={enviar}>
        <h1>{primeiroAcesso ? 'Crie seu acesso' : 'Finanças pessoais'}</h1>
        {primeiroAcesso && <p>Este será o único cadastro. Depois dele, ninguém mais consegue criar conta aqui.</p>}
        <label>
          E-mail
          <input name="email" type="email" autoComplete="username" required autoFocus />
        </label>
        <label>
          {primeiroAcesso ? 'Senha (mínimo de 10 caracteres)' : 'Senha'}
          <input name="senha" type="password" required minLength={primeiroAcesso ? 10 : undefined}
            autoComplete={primeiroAcesso ? 'new-password' : 'current-password'} />
        </label>
        {primeiroAcesso && (
          <label>
            Repita a senha
            <input name="confirmacao" type="password" autoComplete="new-password" required />
          </label>
        )}
        {erro && <p className="erro" role="alert">{erro}</p>}
        <button className="botao" disabled={enviando}>{primeiroAcesso ? 'Criar acesso' : 'Entrar'}</button>
      </form>
    </main>
  );
}
