import { MessageCircle } from 'lucide-react';

import { registrarLembrete, type AvisoDeParcela } from '../api/notificacoes';
import './BotaoLembrar.css';

interface Props {
  aviso: AvisoDeParcela;
  /** Avisa a tela que o lembrete foi aberto agora, para atualizar "Lembrete enviado…". */
  aoLembrar?: (aviso: AvisoDeParcela) => void;
}

/**
 * Abre o WhatsApp da loja com a mensagem pronta e registra o lembrete (RF42).
 * É um link de verdade (wa.me), então funciona mesmo que o registro falhe.
 */
export function BotaoLembrar({ aviso, aoLembrar }: Props) {
  return (
    <a
      className="botao-lembrar"
      href={aviso.linkWhatsApp}
      target="_blank"
      rel="noreferrer"
      aria-label={`Lembrar ${aviso.nomeDaCliente} pelo WhatsApp`}
      onClick={() => {
        registrarLembrete(aviso.parcelaId).catch(() => {});
        aoLembrar?.(aviso);
      }}
    >
      <MessageCircle size={16} aria-hidden="true" />
      Lembrar
    </a>
  );
}
