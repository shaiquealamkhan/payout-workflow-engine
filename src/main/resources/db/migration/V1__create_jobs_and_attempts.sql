CREATE TABLE jobs (
    id UUID             PRIMARY KEY,
    idempotency_key     VARCHAR(255) NOT NULL UNIQUE,
    tenant_id           VARCHAR(100) NOT NULL,
    payload             JSONB NOT NULL,
    status              VARCHAR(50) NOT NULL,
    attempt_count       INT NOT NULL DEFAULT 0,
    max_attempts        INT NOT NULL DEFAULT 5,
    next_run_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    lease_until         TIMESTAMPTZ,
    locked_by           VARCHAR(100),
    fencing_token       BIGINT NOT NULL DEFAULT 0,
    last_error          TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_jobs_status CHECK (
        status IN (
        'PENDING',
        'CLAIMED',
        'RUNNING',
        'SUCCEEDED',
        'RETRYABLE_FAILURE',
        'DEAD_LETTER'
        )
    )
);

CREATE INDEX idx_jobs_status_next_run_at
    ON jobs (status, next_run_at);

CREATE TABLE job_attempts (
    id              UUID PRIMARY KEY,
    job_id          UUID NOT NULL REFERENCES jobs (id),
    attempt_number  INT NOT NULL,
    fencing_token   BIGINT NOT NULL,
    worker_id       VARCHAR(100) NOT NULL,
    status          VARCHAR(50) NOT NULL,
    error_message   TEXT,
    started_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    finished_at     TIMESTAMPTZ,

    CONSTRAINT chk_job_attempts_status CHECK (
        status IN ('STARTED', 'SUCCEEDED', 'FAILED')
    )
);

CREATE INDEX idx_job_attempts_job_id
    ON job_attempts (job_id);