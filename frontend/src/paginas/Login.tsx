import { CircleAlert, Eye, EyeOff } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router';

import { ErroDaApi } from '../api/cliente';
import logo from '../assets/logo.png';
import { useSessao } from '../sessao/Sessao';
import './Login.css';

export function Login() {
  const { usuaria, entrar } = useSessao();
  const navegar = useNavigate();
  const local = useLocation();
  const voltarPara = (local.state as { voltarPara?: string } | null)?.voltarPara ?? '/';

  const [login, setLogin] = useState('');
  const [senha, setSenha] = useState('');
  const [mostrarSenha, setMostrarSenha] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [entrando, setEntrando] = useState(false);

  if (usuaria) {
    return <Navigate to={voltarPara} replace />;
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    setErro(null);
    setEntrando(true);
    try {
      await entrar(login, senha);
      navegar(voltarPara, { replace: true });
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível entrar. Tente de novo.');
    } finally {
      setEntrando(false);
    }
  }

  return (
    <div className="login">
      <form className="login-cartao" onSubmit={enviar}>
        <div className="login-marca">
          <img src={logo} alt="Logo By Carol" />
          <h1>Carol Moda</h1>
        </div>
        <div className="login-campo">
          <label className="rotulo" htmlFor="login">Login</label>
          <input
            id="login"
            className="campo"
            autoComplete="username"
            autoFocus
            required
            value={login}
            onChange={(e) => setLogin(e.target.value)}
          />
        </div>
        <div className="login-campo">
          <label className="rotulo" htmlFor="senha">Senha</label>
          <div className="login-senha">
            <input
              id="senha"
              className="campo"
              type={mostrarSenha ? 'text' : 'password'}
              autoComplete="current-password"
              required
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
            />
            <button
              type="button"
              aria-label={mostrarSenha ? 'Esconder senha' : 'Mostrar senha'}
              onClick={() => setMostrarSenha(!mostrarSenha)}
            >
              {mostrarSenha ? <EyeOff size={18} aria-hidden="true" /> : <Eye size={18} aria-hidden="true" />}
            </button>
          </div>
        </div>
        {erro && (
          <div className="alerta-erro" role="alert">
            <CircleAlert size={18} aria-hidden="true" />
            <span>{erro}</span>
          </div>
        )}
        <button type="submit" className="botao login-entrar" disabled={entrando}>
          {entrando ? 'Entrando…' : 'Entrar'}
        </button>
      </form>
    </div>
  );
}
