CREATE TABLE course_semantic_search_settings
(
    course_id       BIGINT PRIMARY KEY,
    is_enabled      BOOLEAN     NOT NULL DEFAULT FALSE,
    indexing_status VARCHAR(32) NOT NULL DEFAULT 'NOT_INDEXED',
    indexed_at      TIMESTAMP,
    created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT course_semantic_search_settings_indexing_status_check
        CHECK (indexing_status IN ('NOT_INDEXED', 'INDEXING', 'INDEXED'))
);
