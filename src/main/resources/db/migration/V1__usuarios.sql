-- Usuárias do sistema. Todas são donas da loja e têm acesso total (perfil único);
-- o login individual serve para registrar quem fez cada operação.
CREATE TABLE usuario (
    id          BIGSERIAL    PRIMARY KEY,
    nome        VARCHAR(100) NOT NULL,
    login       VARCHAR(50)  NOT NULL,
    senha_hash  VARCHAR(100) NOT NULL,
    ativo       BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_usuario_login UNIQUE (login)
);

COMMENT ON TABLE usuario IS 'Usuárias com login no sistema (RF48)';
COMMENT ON COLUMN usuario.senha_hash IS 'Senha criptografada com BCrypt, nunca em texto puro';
