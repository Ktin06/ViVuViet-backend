-- Module 3: Areas & Routes (4NF)
CREATE TABLE areas (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id  UUID REFERENCES areas(id) ON DELETE RESTRICT,
    code       VARCHAR(50)  NOT NULL,
    name       VARCHAR(160) NOT NULL,
    area_type  VARCHAR(30)  NOT NULL,
    status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_areas_code UNIQUE (code),
    CONSTRAINT ck_areas_no_self_parent CHECK (parent_id IS DISTINCT FROM id),
    CONSTRAINT ck_areas_status         CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX ix_areas_parent_status ON areas (parent_id, status);

CREATE TABLE routes (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          UUID          NOT NULL REFERENCES bus_companies(id) ON DELETE RESTRICT,
    code                VARCHAR(50)   NOT NULL,
    name                VARCHAR(200)  NOT NULL,
    origin_area_id      UUID          NOT NULL REFERENCES areas(id) ON DELETE RESTRICT,
    destination_area_id UUID          NOT NULL REFERENCES areas(id) ON DELETE RESTRICT,
    distance_km         NUMERIC(8, 2),
    duration_minutes    INTEGER,
    base_fare_amount    BIGINT        NOT NULL,
    status              VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT uk_routes_company_code      UNIQUE (company_id, code),
    CONSTRAINT ck_routes_distinct_areas    CHECK (origin_area_id <> destination_area_id),
    CONSTRAINT ck_routes_positive_fare     CHECK (base_fare_amount > 0),
    CONSTRAINT ck_routes_positive_distance CHECK (distance_km IS NULL OR distance_km > 0),
    CONSTRAINT ck_routes_positive_duration CHECK (duration_minutes IS NULL OR duration_minutes > 0),
    CONSTRAINT ck_routes_status            CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX ix_routes_company_status             ON routes (company_id, status);
CREATE INDEX ix_routes_company_origin_destination ON routes (company_id, origin_area_id, destination_area_id);
CREATE INDEX ix_routes_origin_destination         ON routes (origin_area_id, destination_area_id);
