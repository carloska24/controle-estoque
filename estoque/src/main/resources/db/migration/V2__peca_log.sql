-- V2: registro de alteracoes das fichas de peca (editar, desativar, reativar, excluir).
--
-- As entradas, retiradas e ajustes ja ficam na tabela "movimentacao". Esta tabela guarda o que
-- acontece com a FICHA da peca, para sempre saber quem mexeu, quando e o que mudou.
--
-- De proposito NAO ha chave estrangeira (REFERENCES) aqui: quando uma peca que nunca foi usada e
-- excluida de verdade, o registro de que ela existiu e foi excluida precisa continuar existindo.
-- Por isso guardamos tambem o codigo interno e o nome do usuario como texto.
CREATE TABLE peca_log (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    peca_id        BIGINT       NOT NULL,
    codigo_interno VARCHAR(30)  NOT NULL,
    acao           VARCHAR(12)  NOT NULL CHECK (acao IN ('EDITADA', 'DESATIVADA', 'REATIVADA', 'EXCLUIDA')),
    detalhe        TEXT,
    usuario_id     BIGINT       NOT NULL,
    usuario_nome   VARCHAR(100) NOT NULL,
    em             TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_peca_log_peca ON peca_log (peca_id, em DESC);
