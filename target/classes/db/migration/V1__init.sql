CREATE TABLE app_user (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(16)  NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE contact (
    id           BIGSERIAL PRIMARY KEY,
    name_key     VARCHAR(160) NOT NULL UNIQUE,
    name         VARCHAR(120) NOT NULL,
    phone        VARCHAR(10)  NOT NULL,
    last_used_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_contact_last_used_at ON contact (last_used_at);

CREATE TABLE delivery_record (
    id         BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    name       VARCHAR(120) NOT NULL,
    phone      VARCHAR(10)  NOT NULL,
    sms_status VARCHAR(200) NOT NULL DEFAULT 'pending',
    created_by VARCHAR(64)  NOT NULL
);

CREATE INDEX idx_delivery_record_created_at ON delivery_record (created_at);

CREATE TABLE record_signature (
    record_id BIGINT PRIMARY KEY REFERENCES delivery_record (id) ON DELETE CASCADE,
    png       BYTEA NOT NULL
);

CREATE TABLE sms_notice (
    id         BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    name       VARCHAR(120) NOT NULL,
    phone      VARCHAR(10)  NOT NULL,
    status     VARCHAR(200) NOT NULL
);

CREATE INDEX idx_sms_notice_phone_created ON sms_notice (phone, created_at);
CREATE INDEX idx_sms_notice_created_at ON sms_notice (created_at);
