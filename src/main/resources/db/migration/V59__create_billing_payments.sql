CREATE TABLE billing_payments (
                                  id                  BIGSERIAL PRIMARY KEY,
                                  company_id          BIGINT       NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                  actor_user_id       BIGINT       NOT NULL,
                                  idempotency_key     VARCHAR(100) NOT NULL,
                                  plan_code           VARCHAR(32)  NOT NULL,
                                  billing_cycle       VARCHAR(16)  NOT NULL,
                                  amount_paise        BIGINT       NOT NULL,
                                  currency            VARCHAR(8)   NOT NULL DEFAULT 'INR',
                                  razorpay_order_id   VARCHAR(80)  NOT NULL UNIQUE,
                                  razorpay_payment_id VARCHAR(80)  UNIQUE,
                                  status              VARCHAR(20)  NOT NULL DEFAULT 'CREATED',
                                  created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                                  paid_at             TIMESTAMPTZ,
                                  CONSTRAINT uq_billing_company_idempotency UNIQUE (company_id, idempotency_key),
                                  CONSTRAINT chk_billing_status CHECK (status IN ('CREATED', 'PAID', 'FAILED'))
);

CREATE TABLE billing_webhook_events (
                                        id          BIGSERIAL PRIMARY KEY,
                                        event_id    VARCHAR(100) NOT NULL UNIQUE,
                                        event_type  VARCHAR(80)  NOT NULL,
                                        order_id    VARCHAR(80),
                                        payment_id  VARCHAR(80),
                                        received_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_billing_payments_company ON billing_payments (company_id, created_at DESC);
