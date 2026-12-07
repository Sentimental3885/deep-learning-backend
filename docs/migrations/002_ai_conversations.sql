CREATE TABLE ai_conversation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    title VARCHAR(80),
    created_at_ms BIGINT NOT NULL,
    updated_at_ms BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_ai_conversation_owner (user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ai_turn (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    client_request_id CHAR(36) NOT NULL,
    question TEXT NOT NULL,
    answer MEDIUMTEXT,
    model VARCHAR(128),
    status VARCHAR(12) NOT NULL,
    attempt_id CHAR(36),
    pending_until_ms BIGINT,
    created_at_ms BIGINT NOT NULL,
    updated_at_ms BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_turn_request (conversation_id, client_request_id),
    KEY idx_ai_turn_status (conversation_id, status, id),
    CONSTRAINT fk_ai_turn_conversation FOREIGN KEY (conversation_id) REFERENCES ai_conversation (id),
    CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
