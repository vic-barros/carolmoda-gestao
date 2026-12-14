import { CircleAlert, CircleCheck, TriangleAlert } from 'lucide-react';
import type { ReactNode } from 'react';

export function MensagemDeErro({ children }: { children: ReactNode }) {
  return (
    <div className="alerta-erro" role="alert">
      <CircleAlert size={18} aria-hidden="true" />
      <span>{children}</span>
    </div>
  );
}

export function MensagemDeSucesso({ children }: { children: ReactNode }) {
  return (
    <div className="alerta-sucesso" role="status">
      <CircleCheck size={18} aria-hidden="true" />
      <span>{children}</span>
    </div>
  );
}

export function MensagemDeAviso({ children }: { children: ReactNode }) {
  return (
    <div className="alerta-aviso" role="status">
      <TriangleAlert size={18} aria-hidden="true" />
      <span>{children}</span>
    </div>
  );
}

/** Erro de um campo, logo abaixo dele (o id combina com o aria-describedby do campo). */
export function ErroDoCampo({ id, erro }: { id: string; erro?: string }) {
  if (!erro) return null;
  return (
    <span id={id + '-erro'} className="erro-campo">
      {erro}
    </span>
  );
}
