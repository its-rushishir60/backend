CREATE TABLE admins (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(190) NOT NULL,
    password      VARCHAR(100) NOT NULL,
    token_version INT          NOT NULL DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_admins_email UNIQUE (email)
);

CREATE TABLE clients (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    -- Derived from id (CL-000001), so it is filled in right after the insert, in the same transaction.
    client_code       VARCHAR(20)   NULL,
    full_name         VARCHAR(150)  NOT NULL,
    email             VARCHAR(190)  NULL,
    phone             VARCHAR(20)   NOT NULL,
    alternate_phone   VARCHAR(20)   NULL,
    company_name      VARCHAR(150)  NULL,
    business_type     VARCHAR(100)  NULL,
    address           VARCHAR(500)  NULL,
    city              VARCHAR(100)  NULL,
    state             VARCHAR(100)  NULL,
    country           VARCHAR(100)  NULL,
    pincode           VARCHAR(12)   NULL,
    profile_image     VARCHAR(255)  NULL,
    registration_date DATE          NOT NULL,
    agreed_amount     DECIMAL(15,2) NOT NULL,
    description       TEXT          NULL,
    notes             TEXT          NULL,
    archived          BOOLEAN       NOT NULL DEFAULT FALSE,
    version           BIGINT        NOT NULL DEFAULT 0,
    created_at        DATETIME(6)   NOT NULL,
    updated_at        DATETIME(6)   NOT NULL,
    CONSTRAINT uk_clients_code UNIQUE (client_code),
    CONSTRAINT ck_clients_agreed CHECK (agreed_amount >= 0),
    INDEX idx_clients_name (full_name),
    INDEX idx_clients_phone (phone),
    INDEX idx_clients_email (email),
    INDEX idx_clients_company (company_name),
    INDEX idx_clients_archived_registered (archived, registration_date)
);

CREATE TABLE payments (
    id                    BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_code          VARCHAR(20)   NULL,
    client_id             BIGINT        NOT NULL,
    amount                DECIMAL(15,2) NOT NULL,
    payment_date          DATE          NOT NULL,
    payment_method        VARCHAR(20)   NOT NULL,
    transaction_reference VARCHAR(100)  NULL,
    description           VARCHAR(500)  NULL,
    admin_remarks         VARCHAR(500)  NULL,
    status                VARCHAR(10)   NOT NULL,
    idempotency_key       VARCHAR(64)   NOT NULL,
    version               BIGINT        NOT NULL DEFAULT 0,
    created_at            DATETIME(6)   NOT NULL,
    updated_at            DATETIME(6)   NOT NULL,
    CONSTRAINT uk_payments_code UNIQUE (payment_code),
    CONSTRAINT uk_payments_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_payments_client FOREIGN KEY (client_id) REFERENCES clients (id),
    CONSTRAINT ck_payments_amount CHECK (amount > 0),
    CONSTRAINT ck_payments_method CHECK (payment_method IN ('CASH', 'UPI', 'BANK_TRANSFER', 'CHEQUE', 'CARD', 'OTHER')),
    CONSTRAINT ck_payments_status CHECK (status IN ('VALID', 'REVERSED')),
    INDEX idx_payments_client_status (client_id, status),
    INDEX idx_payments_date (payment_date),
    INDEX idx_payments_method (payment_method)
);

CREATE TABLE payment_attachments (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_id  BIGINT       NOT NULL,
    file_name   VARCHAR(255) NOT NULL,
    file_path   VARCHAR(255) NOT NULL,
    file_type   VARCHAR(100) NOT NULL,
    file_size   BIGINT       NOT NULL,
    uploaded_at DATETIME(6)  NOT NULL,
    removed_at  DATETIME(6)  NULL,
    CONSTRAINT uk_attachments_path UNIQUE (file_path),
    CONSTRAINT fk_attachments_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    INDEX idx_attachments_uploaded (uploaded_at)
);

CREATE TABLE client_notes (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    client_id  BIGINT      NOT NULL,
    note       TEXT        NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    deleted_at DATETIME(6) NULL,
    CONSTRAINT fk_notes_client FOREIGN KEY (client_id) REFERENCES clients (id)
);

CREATE TABLE client_activity_logs (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    client_id     BIGINT       NOT NULL,
    activity_type VARCHAR(40)  NOT NULL,
    description   VARCHAR(500) NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT fk_activity_client FOREIGN KEY (client_id) REFERENCES clients (id),
    INDEX idx_activity_client_created (client_id, created_at),
    INDEX idx_activity_created (created_at)
);

CREATE TABLE payment_audit_logs (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_id      BIGINT       NOT NULL,
    admin_id        BIGINT       NOT NULL,
    action          VARCHAR(30)  NOT NULL,
    reason          VARCHAR(500) NULL,
    previous_values JSON         NULL,
    updated_values  JSON         NULL,
    created_at      DATETIME(6)  NOT NULL,
    CONSTRAINT fk_audit_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    CONSTRAINT fk_audit_admin FOREIGN KEY (admin_id) REFERENCES admins (id),
    INDEX idx_audit_payment_created (payment_id, created_at)
);
