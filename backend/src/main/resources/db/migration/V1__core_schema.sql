-- CKD Care core schema

CREATE TABLE app_user (
    id              BIGSERIAL PRIMARY KEY,
    username        VARCHAR(60)  NOT NULL UNIQUE,
    password_hash   VARCHAR(100) NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    email           VARCHAR(160),
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('JUNIOR', 'ATTENDING', 'ADMIN')),
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'DISABLED')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    decided_by_id   BIGINT REFERENCES app_user (id),
    decided_at      TIMESTAMPTZ
);

CREATE TABLE patient (
    id              BIGSERIAL PRIMARY KEY,
    mrn             VARCHAR(40)  NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    age             INTEGER      NOT NULL CHECK (age BETWEEN 0 AND 120),
    sex             VARCHAR(10)  NOT NULL CHECK (sex IN ('MALE', 'FEMALE', 'OTHER')),
    care_pathway    VARCHAR(30)  NOT NULL DEFAULT 'HEMODIALYSIS',
    archived        BOOLEAN      NOT NULL DEFAULT FALSE,
    created_by_id   BIGINT REFERENCES app_user (id),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_patient_mrn ON patient (lower(mrn));
CREATE INDEX ix_patient_name ON patient (lower(full_name));

-- One visit = one dated set of laboratory results (some values may be reused
-- from earlier measurements, which is why every test keeps its own date).
CREATE TABLE visit (
    id                      BIGSERIAL PRIMARY KEY,
    patient_id              BIGINT       NOT NULL REFERENCES patient (id),
    visit_date              DATE         NOT NULL,
    pth                     NUMERIC(7,1) NOT NULL,
    pth_measured_on         DATE         NOT NULL,
    calcium                 NUMERIC(4,2) NOT NULL,
    albumin                 NUMERIC(3,2),
    phosphate               NUMERIC(4,2) NOT NULL,
    chemistry_measured_on   DATE         NOT NULL,
    corrected_calcium       NUMERIC(4,2) NOT NULL,
    vitamin_d25             NUMERIC(5,1),
    lar_score               NUMERIC(4,1) NOT NULL,
    lar_measured_on         DATE         NOT NULL,
    echo_result             VARCHAR(10)  NOT NULL CHECK (echo_result IN ('POSITIVE', 'NEGATIVE')),
    echo_measured_on        DATE         NOT NULL,
    patient_group           SMALLINT     NOT NULL CHECK (patient_group IN (1, 2)),
    pth_section             VARCHAR(10)  NOT NULL CHECK (pth_section IN ('HIGH', 'TARGET', 'LOW')),
    archived                BOOLEAN      NOT NULL DEFAULT FALSE,
    created_by_id           BIGINT REFERENCES app_user (id),
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_visit_patient_date ON visit (patient_id, visit_date) WHERE NOT archived;
CREATE INDEX ix_visit_patient ON visit (patient_id, visit_date);

CREATE TABLE drug (
    id                          BIGSERIAL PRIMARY KEY,
    code                        VARCHAR(40)  NOT NULL UNIQUE,
    name                        VARCHAR(80)  NOT NULL,
    drug_class                  VARCHAR(30)  NOT NULL CHECK (drug_class IN
                                    ('CINACALCET', 'CALCITRIOL', 'VITAMIN_D_ANALOG', 'CPB', 'NCPB', 'NUTRITIONAL_VITAMIN_D')),
    default_unit                VARCHAR(20)  NOT NULL,
    elemental_calcium_fraction  NUMERIC(4,3),
    active                      BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE prescription (
    id                  BIGSERIAL PRIMARY KEY,
    visit_id            BIGINT       NOT NULL UNIQUE REFERENCES visit (id),
    status              VARCHAR(12)  NOT NULL CHECK (status IN ('DRAFT', 'SUBMITTED', 'RETURNED', 'APPROVED')),
    dialysate_calcium   NUMERIC(3,2),
    clinician_note      VARCHAR(2000),
    return_note         VARCHAR(2000),
    author_id           BIGINT       NOT NULL REFERENCES app_user (id),
    approver_id         BIGINT REFERENCES app_user (id),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    submitted_at        TIMESTAMPTZ,
    approved_at         TIMESTAMPTZ,
    version             BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX ix_prescription_status ON prescription (status);

CREATE TABLE prescription_item (
    id                  BIGSERIAL PRIMARY KEY,
    prescription_id     BIGINT        NOT NULL REFERENCES prescription (id) ON DELETE CASCADE,
    drug_id             BIGINT        NOT NULL REFERENCES drug (id),
    dose                NUMERIC(8,2)  NOT NULL CHECK (dose >= 0),
    unit                VARCHAR(20)   NOT NULL,
    frequency           VARCHAR(60)   NOT NULL,
    daily_equivalent    NUMERIC(8,2)  NOT NULL CHECK (daily_equivalent >= 0)
);

-- Snapshot of the rule-based recommendation shown when the prescription was drafted.
CREATE TABLE prescription_recommendation (
    id                  BIGSERIAL PRIMARY KEY,
    prescription_id     BIGINT        NOT NULL REFERENCES prescription (id) ON DELETE CASCADE,
    target              VARCHAR(30)   NOT NULL,
    action              VARCHAR(30)   NOT NULL,
    applicable          BOOLEAN       NOT NULL,
    note                VARCHAR(500)
);
