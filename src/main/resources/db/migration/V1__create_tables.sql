-- Pautas (agendas/topics)
CREATE TABLE pauta (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titulo     VARCHAR(255)  NOT NULL,
    descricao  TEXT,
    criado_em  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Index para ordenação cronológica na listagem paginada
CREATE INDEX idx_pauta_criado_em ON pauta(criado_em DESC);

-- Sessões de votação
CREATE TABLE sessao_votacao (
    id           BIGINT    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pauta_id     BIGINT    NOT NULL REFERENCES pauta(id),
    abertura     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    encerramento TIMESTAMP NOT NULL,
    CONSTRAINT uq_sessao_pauta UNIQUE (pauta_id)
);

-- findByPautaId e existsByPautaId já cobertos pela UNIQUE constraint acima.
-- Index separado para checagem de sessão aberta por tempo de encerramento
CREATE INDEX idx_sessao_encerramento ON sessao_votacao(encerramento);

-- Votos
CREATE TABLE voto (
    id           BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sessao_id    BIGINT      NOT NULL REFERENCES sessao_votacao(id),
    associado_id VARCHAR(50) NOT NULL,
    resposta     BOOLEAN     NOT NULL,
    votado_em    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_voto_associado_sessao UNIQUE (sessao_id, associado_id)
);

-- uq_voto_associado_sessao já cobre existsBySessaoIdAndAssociadoId (duplicate check).
-- Covering index para as três queries de contagem: total, Sim e Não.
-- Inclui resposta para evitar heap fetch — o banco resolve COUNT direto no índice.
CREATE INDEX idx_voto_sessao_resposta ON voto(sessao_id, resposta);