-- Module 4: Vehicles, Documents & Seat Layouts (4NF)
CREATE TABLE vehicles (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id         UUID         NOT NULL REFERENCES bus_companies(id) ON DELETE RESTRICT,
    plate_normalized   VARCHAR(20)  NOT NULL,
    vehicle_model      VARCHAR(120) NOT NULL,
    passenger_capacity INTEGER      NOT NULL,
    vehicle_type       VARCHAR(120),
    manufacturing_year INTEGER,
    fuel_type          VARCHAR(80),
    color              VARCHAR(80),
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_vehicles_company_plate UNIQUE (company_id, plate_normalized),
    CONSTRAINT ck_vehicles_capacity CHECK (passenger_capacity > 0),
    CONSTRAINT ck_vehicles_year     CHECK (manufacturing_year IS NULL OR (manufacturing_year BETWEEN 1980 AND 2100)),
    CONSTRAINT ck_vehicles_status   CHECK (status IN ('ACTIVE', 'MAINTENANCE', 'RETIRED'))
);

CREATE INDEX ix_vehicles_company_status ON vehicles (company_id, status);

CREATE TABLE vehicle_documents (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id      UUID         NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    document_type   VARCHAR(40)  NOT NULL,
    document_number VARCHAR(120),
    issuer          VARCHAR(120),
    description     VARCHAR(255),
    issued_on       DATE,
    expires_on      DATE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_vehicle_documents_type UNIQUE (vehicle_id, document_type),
    CONSTRAINT ck_vehicle_documents_type CHECK (document_type IN (
        'REGISTRATION', 'INSPECTION', 'LIABILITY_INSURANCE', 'PHYSICAL_DAMAGE_INSURANCE'
    )),
    CONSTRAINT ck_vehicle_documents_dates CHECK (
        issued_on IS NULL OR expires_on IS NULL OR expires_on >= issued_on
    )
);

CREATE INDEX ix_vehicle_documents_expires ON vehicle_documents (document_type, expires_on);

CREATE TABLE seat_layouts (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID         NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    name       VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_seat_layouts_vehicle UNIQUE (vehicle_id)
);

CREATE TABLE seat_layout_seats (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seat_layout_id UUID        NOT NULL REFERENCES seat_layouts(id) ON DELETE CASCADE,
    seat_code      VARCHAR(20) NOT NULL,
    row_no         INTEGER     NOT NULL,
    column_no      INTEGER     NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uk_layout_seat_code     UNIQUE (seat_layout_id, seat_code),
    CONSTRAINT uk_layout_seat_position UNIQUE (seat_layout_id, row_no, column_no),
    CONSTRAINT ck_layout_seat_coords   CHECK (row_no >= 1 AND column_no >= 1)
);
