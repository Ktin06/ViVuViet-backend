-- Module 2: Bus Companies & HR (4NF, 1 driver = 1 company)
CREATE TABLE bus_companies (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(160) NOT NULL,
    slug       VARCHAR(100) NOT NULL,
    hotline    VARCHAR(30),
    timezone   VARCHAR(64)  NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
    status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_bus_companies_slug UNIQUE (slug),
    CONSTRAINT ck_bus_companies_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

CREATE TABLE company_members (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID        NOT NULL REFERENCES bus_companies(id) ON DELETE RESTRICT,
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status     VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at  TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uk_company_members_company_user UNIQUE (company_id, user_id),
    CONSTRAINT ck_company_members_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

CREATE INDEX ix_company_members_user_status ON company_members (user_id, status);

CREATE TABLE company_member_roles (
    membership_id UUID        NOT NULL REFERENCES company_members(id) ON DELETE CASCADE,
    role          VARCHAR(30) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT pk_company_member_roles PRIMARY KEY (membership_id, role),
    CONSTRAINT ck_company_member_roles_role CHECK (role IN ('COMPANY_ADMIN', 'DRIVER'))
);

CREATE TABLE driver_profiles (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    membership_id      UUID         NOT NULL REFERENCES company_members(id) ON DELETE CASCADE,
    employee_code      VARCHAR(50),
    license_number     VARCHAR(50)  NOT NULL,
    license_class      VARCHAR(30)  NOT NULL,
    license_expires_on DATE         NOT NULL,
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    status_note        VARCHAR(500),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_driver_profiles_membership     UNIQUE (membership_id),
    CONSTRAINT uk_driver_profiles_license_number UNIQUE (license_number),
    CONSTRAINT ck_driver_profiles_license_blank  CHECK (btrim(license_number) <> ''),
    CONSTRAINT ck_driver_profiles_status         CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);
