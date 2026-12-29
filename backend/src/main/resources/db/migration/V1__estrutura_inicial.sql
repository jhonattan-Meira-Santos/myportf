CREATE TABLE usuario (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    nome             VARCHAR(120) NOT NULL,
    email            VARCHAR(180) NOT NULL,
    senha_hash       VARCHAR(100),
    papel            VARCHAR(20)  NOT NULL,
    ativo            BOOLEAN      NOT NULL DEFAULT TRUE,
    versao_senha     INT          NOT NULL DEFAULT 0,
    criado_em        DATETIME(6)  NOT NULL,
    CONSTRAINT uk_usuario_email UNIQUE (email)
);

CREATE TABLE convite (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id  BIGINT      NOT NULL,
    token_hash  VARCHAR(64)    NOT NULL,
    expira_em   DATETIME(6) NOT NULL,
    usado_em    DATETIME(6),
    CONSTRAINT uk_convite_token UNIQUE (token_hash),
    CONSTRAINT fk_convite_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
);

CREATE TABLE corretor (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id     BIGINT       NOT NULL,
    slug           VARCHAR(63)  NOT NULL,
    nome_exibicao  VARCHAR(120) NOT NULL,
    creci          VARCHAR(30),
    whatsapp       VARCHAR(20),
    bio            VARCHAR(1000),
    foto           VARCHAR(80),
    ativo          BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em      DATETIME(6)  NOT NULL,
    CONSTRAINT uk_corretor_slug UNIQUE (slug),
    CONSTRAINT uk_corretor_usuario UNIQUE (usuario_id),
    CONSTRAINT fk_corretor_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id)
);

CREATE TABLE comodidade (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    corretor_id  BIGINT,
    nome         VARCHAR(60) NOT NULL,
    CONSTRAINT uk_comodidade UNIQUE (corretor_id, nome),
    CONSTRAINT fk_comodidade_corretor FOREIGN KEY (corretor_id) REFERENCES corretor (id)
);

CREATE TABLE condominio (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    corretor_id  BIGINT       NOT NULL,
    nome         VARCHAR(120) NOT NULL,
    descricao    VARCHAR(2000),
    cep          VARCHAR(9),
    logradouro   VARCHAR(160),
    numero       VARCHAR(20),
    bairro       VARCHAR(100),
    cidade       VARCHAR(100),
    uf           VARCHAR(2),
    CONSTRAINT fk_condominio_corretor FOREIGN KEY (corretor_id) REFERENCES corretor (id)
);

CREATE TABLE condominio_comodidade (
    condominio_id  BIGINT NOT NULL,
    comodidade_id  BIGINT NOT NULL,
    PRIMARY KEY (condominio_id, comodidade_id),
    CONSTRAINT fk_cc_condominio FOREIGN KEY (condominio_id) REFERENCES condominio (id) ON DELETE CASCADE,
    CONSTRAINT fk_cc_comodidade FOREIGN KEY (comodidade_id) REFERENCES comodidade (id)
);

CREATE TABLE anuncio (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    corretor_id         BIGINT        NOT NULL,
    condominio_id       BIGINT,
    titulo              VARCHAR(120)  NOT NULL,
    descricao           VARCHAR(5000) NOT NULL,
    finalidade          VARCHAR(20)   NOT NULL,
    tipo_imovel         VARCHAR(30)   NOT NULL,
    valor               DECIMAL(15, 2),
    valor_condominio    DECIMAL(15, 2),
    valor_iptu          DECIMAL(15, 2),
    iptu_periodicidade  VARCHAR(10),
    cep                 VARCHAR(9),
    logradouro          VARCHAR(160)  NOT NULL,
    numero              VARCHAR(20),
    complemento         VARCHAR(80),
    bairro              VARCHAR(100)  NOT NULL,
    cidade              VARCHAR(100)  NOT NULL,
    uf                  VARCHAR(2)       NOT NULL,
    quartos             INT           NOT NULL,
    banheiros           INT           NOT NULL,
    vagas               INT           NOT NULL,
    disponivel          BOOLEAN       NOT NULL DEFAULT TRUE,
    status              VARCHAR(20)   NOT NULL,
    publicado_em        DATETIME(6),
    criado_em           DATETIME(6)   NOT NULL,
    atualizado_em       DATETIME(6)   NOT NULL,
    CONSTRAINT fk_anuncio_corretor FOREIGN KEY (corretor_id) REFERENCES corretor (id),
    CONSTRAINT fk_anuncio_condominio FOREIGN KEY (condominio_id) REFERENCES condominio (id),
    INDEX ix_anuncio_vitrine (corretor_id, status, disponivel, publicado_em)
);

CREATE TABLE anuncio_foto (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    anuncio_id  BIGINT      NOT NULL,
    arquivo     VARCHAR(80) NOT NULL,
    ordem       INT         NOT NULL,
    largura     INT         NOT NULL,
    altura      INT         NOT NULL,
    CONSTRAINT fk_foto_anuncio FOREIGN KEY (anuncio_id) REFERENCES anuncio (id),
    INDEX ix_foto_ordem (anuncio_id, ordem)
);

-- Credenciais do app da plataforma (linha única) e tokens dos corretores: sempre cifrados.
CREATE TABLE configuracao_meta (
    id                  BIGINT PRIMARY KEY,
    app_id_cifrado      VARCHAR(500) NOT NULL,
    app_secret_cifrado  VARCHAR(500) NOT NULL,
    config_id           VARCHAR(60)
);

CREATE TABLE conexao_meta (
    corretor_id           BIGINT PRIMARY KEY,
    token_usuario_cifrado TEXT        NOT NULL,
    token_expira_em       DATETIME(6),
    token_pagina_cifrado  TEXT,
    pagina_id             VARCHAR(60),
    pagina_nome           VARCHAR(200),
    instagram_id          VARCHAR(60),
    instagram_usuario     VARCHAR(100),
    catalogo_id           VARCHAR(60),
    catalogo_nome         VARCHAR(200),
    reconectar            BOOLEAN     NOT NULL DEFAULT FALSE,
    conectado_em          DATETIME(6) NOT NULL,
    CONSTRAINT fk_conexao_corretor FOREIGN KEY (corretor_id) REFERENCES corretor (id)
);

-- Também é a fila de sincronização: proxima_execucao preenchida = há trabalho pendente.
-- anuncio_id nulo = anúncio excluído, aguardando remover o post da rede.
CREATE TABLE publicacao (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    corretor_id       BIGINT      NOT NULL,
    anuncio_id        BIGINT,
    canal             VARCHAR(20) NOT NULL,
    vinculado         BOOLEAN     NOT NULL,
    situacao          VARCHAR(20) NOT NULL,
    titulo            VARCHAR(120) NOT NULL,
    conta_id          VARCHAR(60),
    id_externo        VARCHAR(120),
    link              VARCHAR(500),
    erro              VARCHAR(500),
    conteudo          MEDIUMTEXT,
    etapa             TEXT,
    revisao           INT         NOT NULL DEFAULT 0,
    tentativas        INT         NOT NULL DEFAULT 0,
    proxima_execucao  DATETIME(6),
    bloqueado_ate     DATETIME(6),
    sincronizado_em   DATETIME(6),
    CONSTRAINT uk_publicacao UNIQUE (anuncio_id, canal),
    CONSTRAINT fk_publicacao_corretor FOREIGN KEY (corretor_id) REFERENCES corretor (id),
    CONSTRAINT fk_publicacao_anuncio FOREIGN KEY (anuncio_id) REFERENCES anuncio (id),
    INDEX ix_publicacao_fila (proxima_execucao)
);
