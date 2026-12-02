-- =====================================================================
-- Controle de Estoque de Pecas - Manutencao SMT
-- Etapa 1.1: Esquema do banco de dados (PostgreSQL 14+)
-- Regra central: o SALDO nunca e digitado. Ele e calculado pela soma
-- das movimentacoes, e as movimentacoes nunca sao alteradas/apagadas.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. USUARIOS
-- ---------------------------------------------------------------------
CREATE TABLE usuario (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome        VARCHAR(100) NOT NULL,
    login       VARCHAR(50)  NOT NULL UNIQUE,
    senha_hash  VARCHAR(100) NOT NULL,              -- bcrypt, gerado pela aplicacao
    perfil      VARCHAR(10)  NOT NULL
                CHECK (perfil IN ('ADMIN', 'OPERADOR')),
    ativo       BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 2. CADASTROS DE APOIO
-- ---------------------------------------------------------------------
CREATE TABLE fabricante (
    id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome  VARCHAR(100) NOT NULL UNIQUE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE fornecedor (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome    VARCHAR(100) NOT NULL UNIQUE,
    contato VARCHAR(200),
    ativo   BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE maquina (
    id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome   VARCHAR(100) NOT NULL UNIQUE,
    modelo VARCHAR(100),
    linha  VARCHAR(50),
    ativo  BOOLEAN NOT NULL DEFAULT TRUE
);

-- Posicao fisica: Armario > Prateleira > Gaveta (ex.: A-02-C)
CREATE TABLE posicao (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    armario    VARCHAR(20) NOT NULL,
    prateleira VARCHAR(20) NOT NULL,
    gaveta     VARCHAR(20) NOT NULL,
    codigo     VARCHAR(70) GENERATED ALWAYS AS
               (armario || '-' || prateleira || '-' || gaveta) STORED,
    ativo      BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (armario, prateleira, gaveta)
);

-- ---------------------------------------------------------------------
-- 3. PECA (a "ficha" da peca, cadastrada uma unica vez)
-- ---------------------------------------------------------------------
CREATE TABLE peca (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo_interno    VARCHAR(30)  NOT NULL UNIQUE,   -- gerado pelo sistema (etiqueta QR)
    codigo_barras     VARCHAR(60)  UNIQUE,            -- opcional: nem toda peca tem
    part_number       VARCHAR(80),                    -- codigo do fabricante
    nome              VARCHAR(150) NOT NULL,
    descricao         TEXT,
    unidade           VARCHAR(10)  NOT NULL DEFAULT 'UN',
    fabricante_id     BIGINT REFERENCES fabricante(id),
    controla_validade BOOLEAN      NOT NULL DEFAULT FALSE,
    ponto_pedido      NUMERIC(12,3) CHECK (ponto_pedido IS NULL OR ponto_pedido >= 0),
    qtd_sugerida      NUMERIC(12,3) CHECK (qtd_sugerida IS NULL OR qtd_sugerida > 0),
    foto_caminho      VARCHAR(255),
    ativo             BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_por        BIGINT       NOT NULL REFERENCES usuario(id),
    criado_em         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_peca_nome          ON peca (lower(nome));
CREATE INDEX idx_peca_part_number   ON peca (lower(part_number));
CREATE INDEX idx_peca_fabricante    ON peca (fabricante_id);

-- Uma peca pode ter varios fornecedores e servir em varias maquinas
CREATE TABLE peca_fornecedor (
    peca_id       BIGINT NOT NULL REFERENCES peca(id) ON DELETE CASCADE,
    fornecedor_id BIGINT NOT NULL REFERENCES fornecedor(id),
    PRIMARY KEY (peca_id, fornecedor_id)
);

CREATE TABLE peca_maquina (
    peca_id    BIGINT NOT NULL REFERENCES peca(id) ON DELETE CASCADE,
    maquina_id BIGINT NOT NULL REFERENCES maquina(id),
    PRIMARY KEY (peca_id, maquina_id)
);
CREATE INDEX idx_peca_maquina_maquina ON peca_maquina (maquina_id);

-- ---------------------------------------------------------------------
-- 4. LOTE (agrupa entradas com mesma validade/lote)
-- validade NULL = validade indeterminada
-- ---------------------------------------------------------------------
CREATE TABLE lote (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    peca_id      BIGINT NOT NULL REFERENCES peca(id),
    numero_lote  VARCHAR(50),
    validade     DATE,
    nota_fiscal  VARCHAR(50),
    criado_em    TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Evita duplicar o mesmo lote da mesma peca
CREATE UNIQUE INDEX uq_lote
    ON lote (peca_id, COALESCE(numero_lote, ''), COALESCE(validade, DATE '9999-12-31'));

-- ---------------------------------------------------------------------
-- 5. MOVIMENTACAO (livro-razao do estoque; so recebe INSERT)
-- ---------------------------------------------------------------------
CREATE TABLE movimentacao (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    peca_id        BIGINT NOT NULL REFERENCES peca(id),
    lote_id        BIGINT NOT NULL REFERENCES lote(id),
    posicao_id     BIGINT NOT NULL REFERENCES posicao(id),
    tipo           VARCHAR(12) NOT NULL
                   CHECK (tipo IN ('ENTRADA','SAIDA','DEVOLUCAO','AJUSTE_POS','AJUSTE_NEG')),
    condicao       VARCHAR(5)  NOT NULL
                   CHECK (condicao IN ('NOVA','USADA','RUIM')),
    quantidade     NUMERIC(12,3) NOT NULL CHECK (quantidade > 0),
    maquina_id     BIGINT REFERENCES maquina(id),   -- maquina de destino (SAIDA) ou origem
    motivo         VARCHAR(30),
    observacao     TEXT,
    usuario_id     BIGINT NOT NULL REFERENCES usuario(id),   -- quem fez
    autorizado_por BIGINT REFERENCES usuario(id),            -- admin que autorizou
    saida_origem_id BIGINT REFERENCES movimentacao(id),      -- DEVOLUCAO aponta para a SAIDA
    data_hora      TIMESTAMPTZ NOT NULL DEFAULT now(),

    -- SAIDA exige maquina de destino e motivo
    CONSTRAINT ck_saida_dados CHECK (
        tipo <> 'SAIDA' OR (maquina_id IS NOT NULL AND motivo IS NOT NULL)),
    -- Motivos permitidos na saida
    CONSTRAINT ck_motivo CHECK (
        motivo IS NULL OR motivo IN
        ('CORRETIVA','PREVENTIVA','VENCIMENTO','OUTROS')),
    -- Retirada de peca USADA exige autorizacao de administrador
    CONSTRAINT ck_saida_usada_autorizada CHECK (
        NOT (tipo = 'SAIDA' AND condicao = 'USADA') OR autorizado_por IS NOT NULL),
    -- Ajuste exige observacao (justificativa)
    CONSTRAINT ck_ajuste_justificado CHECK (
        tipo NOT IN ('AJUSTE_POS','AJUSTE_NEG') OR (observacao IS NOT NULL AND length(trim(observacao)) > 0)),
    -- Devolucao deve apontar a saida original
    CONSTRAINT ck_devolucao_origem CHECK (
        (tipo = 'DEVOLUCAO') = (saida_origem_id IS NOT NULL))
);

CREATE INDEX idx_mov_peca_data  ON movimentacao (peca_id, data_hora DESC);
CREATE INDEX idx_mov_saldo      ON movimentacao (peca_id, lote_id, posicao_id, condicao);
CREATE INDEX idx_mov_usuario    ON movimentacao (usuario_id);
CREATE INDEX idx_mov_maquina    ON movimentacao (maquina_id);
CREATE INDEX idx_mov_data       ON movimentacao (data_hora DESC);

-- ---------------------------------------------------------------------
-- 6. REGRAS DE NEGOCIO NO BANCO (ultima linha de defesa)
-- ---------------------------------------------------------------------

-- 6.1 Funcao auxiliar: quantidade com sinal de uma movimentacao
CREATE FUNCTION fn_sinal(p_tipo TEXT) RETURNS INT
LANGUAGE sql IMMUTABLE AS $$
    SELECT CASE WHEN p_tipo IN ('ENTRADA','DEVOLUCAO','AJUSTE_POS') THEN 1 ELSE -1 END
$$;

-- 6.2 Valida cada nova movimentacao
CREATE FUNCTION fn_validar_movimentacao() RETURNS TRIGGER
LANGUAGE plpgsql AS $$
DECLARE
    v_ctrl_validade BOOLEAN;
    v_validade      DATE;
    v_lote_peca     BIGINT;
    v_saldo         NUMERIC;
    v_perfil        VARCHAR;
BEGIN
    -- O lote precisa pertencer a mesma peca
    SELECT peca_id, validade INTO v_lote_peca, v_validade FROM lote WHERE id = NEW.lote_id;
    IF v_lote_peca IS DISTINCT FROM NEW.peca_id THEN
        RAISE EXCEPTION 'Lote % nao pertence a peca %', NEW.lote_id, NEW.peca_id;
    END IF;

    -- Peca com validade controlada exige data de validade no lote (nas entradas)
    IF NEW.tipo IN ('ENTRADA','AJUSTE_POS') THEN
        SELECT controla_validade INTO v_ctrl_validade FROM peca WHERE id = NEW.peca_id;
        IF v_ctrl_validade AND v_validade IS NULL THEN
            RAISE EXCEPTION 'A peca % controla validade: informe a validade do lote', NEW.peca_id;
        END IF;
    END IF;

    -- Quem autoriza precisa ser ADMIN ativo
    IF NEW.autorizado_por IS NOT NULL THEN
        SELECT perfil INTO v_perfil FROM usuario WHERE id = NEW.autorizado_por AND ativo;
        IF v_perfil IS DISTINCT FROM 'ADMIN' THEN
            RAISE EXCEPTION 'Autorizacao exige um usuario ADMIN ativo';
        END IF;
    END IF;

    -- Impede saldo negativo (SAIDA e AJUSTE_NEG)
    IF NEW.tipo IN ('SAIDA','AJUSTE_NEG') THEN
        -- Trava por peca para evitar duas retiradas simultaneas na mesma peca
        PERFORM pg_advisory_xact_lock(NEW.peca_id);

        SELECT COALESCE(SUM(fn_sinal(tipo) * quantidade), 0) INTO v_saldo
        FROM movimentacao
        WHERE peca_id = NEW.peca_id AND lote_id = NEW.lote_id
          AND posicao_id = NEW.posicao_id AND condicao = NEW.condicao;

        IF v_saldo < NEW.quantidade THEN
            RAISE EXCEPTION 'Saldo insuficiente (disponivel: %, solicitado: %)',
                            v_saldo, NEW.quantidade;
        END IF;
    END IF;

    -- Devolucao: nao pode devolver mais do que foi retirado
    IF NEW.tipo = 'DEVOLUCAO' THEN
        PERFORM pg_advisory_xact_lock(NEW.peca_id);
        IF NEW.quantidade > (
            SELECT s.quantidade - COALESCE((
                SELECT SUM(d.quantidade) FROM movimentacao d
                WHERE d.tipo = 'DEVOLUCAO' AND d.saida_origem_id = s.id), 0)
            FROM movimentacao s
            WHERE s.id = NEW.saida_origem_id AND s.tipo = 'SAIDA'
              AND s.peca_id = NEW.peca_id) THEN
            RAISE EXCEPTION 'Devolucao maior que o pendente da saida %', NEW.saida_origem_id;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_validar_movimentacao
    BEFORE INSERT ON movimentacao
    FOR EACH ROW EXECUTE FUNCTION fn_validar_movimentacao();

-- 6.3 Historico imutavel: proibe UPDATE e DELETE
CREATE FUNCTION fn_bloquear_alteracao() RETURNS TRIGGER
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Movimentacoes nao podem ser alteradas ou apagadas. Use um ajuste.';
END;
$$;

CREATE TRIGGER trg_movimentacao_imutavel
    BEFORE UPDATE OR DELETE ON movimentacao
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_alteracao();

CREATE TRIGGER trg_movimentacao_sem_truncate
    BEFORE TRUNCATE ON movimentacao
    FOR EACH STATEMENT EXECUTE FUNCTION fn_bloquear_alteracao();

-- ---------------------------------------------------------------------
-- 7. VIEWS DE SALDO, REPOSICAO E VENCIMENTO
-- ---------------------------------------------------------------------

-- 7.1 Saldo detalhado: por peca, lote, posicao e condicao
CREATE VIEW v_saldo AS
SELECT m.peca_id, m.lote_id, m.posicao_id, m.condicao,
       SUM(fn_sinal(m.tipo) * m.quantidade) AS saldo
FROM movimentacao m
GROUP BY m.peca_id, m.lote_id, m.posicao_id, m.condicao
HAVING SUM(fn_sinal(m.tipo) * m.quantidade) <> 0;

-- 7.2 Saldo por peca: disponivel = NOVA + USADA; RUIM fica separado
CREATE VIEW v_saldo_peca AS
SELECT p.id AS peca_id, p.codigo_interno, p.nome, p.unidade, p.ponto_pedido, p.qtd_sugerida,
       COALESCE(SUM(s.saldo) FILTER (WHERE s.condicao = 'NOVA'),  0) AS saldo_nova,
       COALESCE(SUM(s.saldo) FILTER (WHERE s.condicao = 'USADA'), 0) AS saldo_usada,
       COALESCE(SUM(s.saldo) FILTER (WHERE s.condicao = 'RUIM'),  0) AS saldo_ruim,
       COALESCE(SUM(s.saldo) FILTER (WHERE s.condicao IN ('NOVA','USADA')), 0) AS saldo_disponivel
FROM peca p
LEFT JOIN v_saldo s ON s.peca_id = p.id
WHERE p.ativo
GROUP BY p.id;

-- 7.3 Pecas que precisam de reposicao (alerta do painel)
CREATE VIEW v_reposicao AS
SELECT *
FROM v_saldo_peca
WHERE ponto_pedido IS NOT NULL
  AND saldo_disponivel <= ponto_pedido;

-- 7.4 Itens com validade: dias restantes e faixa de alerta
CREATE VIEW v_vencimentos AS
SELECT s.peca_id, p.nome, l.id AS lote_id, l.numero_lote, l.validade,
       (l.validade - CURRENT_DATE) AS dias_restantes,
       CASE
           WHEN l.validade < CURRENT_DATE            THEN 'VENCIDO'
           WHEN l.validade <= CURRENT_DATE + 7       THEN 'ATE_7_DIAS'
           WHEN l.validade <= CURRENT_DATE + 15      THEN 'ATE_15_DIAS'
           WHEN l.validade <= CURRENT_DATE + 30      THEN 'ATE_30_DIAS'
       END AS faixa,
       SUM(s.saldo) AS saldo
FROM v_saldo s
JOIN lote l ON l.id = s.lote_id
JOIN peca p ON p.id = s.peca_id
WHERE l.validade IS NOT NULL
  AND l.validade <= CURRENT_DATE + 30
  AND s.condicao IN ('NOVA','USADA')
GROUP BY s.peca_id, p.nome, l.id, l.numero_lote, l.validade
HAVING SUM(s.saldo) > 0;

-- 7.5 Ordem de retirada PEPS (primeiro que vence, primeiro que sai)
CREATE VIEW v_peps AS
SELECT s.peca_id, s.lote_id, s.posicao_id, s.condicao, s.saldo,
       l.validade, po.codigo AS posicao_codigo,
       ROW_NUMBER() OVER (
           PARTITION BY s.peca_id
           ORDER BY l.validade ASC NULLS LAST, l.criado_em ASC) AS ordem
FROM v_saldo s
JOIN lote l     ON l.id = s.lote_id
JOIN posicao po ON po.id = s.posicao_id
WHERE s.condicao IN ('NOVA','USADA') AND s.saldo > 0;

-- 7.6 Onde esta cada peca (para a tela de busca)
CREATE VIEW v_localizacao AS
SELECT s.peca_id, po.codigo AS posicao, s.condicao, SUM(s.saldo) AS saldo
FROM v_saldo s
JOIN posicao po ON po.id = s.posicao_id
GROUP BY s.peca_id, po.codigo, s.condicao;
