-- Module 5: Trip Operations, Assignments, History & Incidents (4NF)
CREATE TABLE trips (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    route_id                 UUID          NOT NULL REFERENCES routes(id) ON DELETE RESTRICT,
    trip_code                VARCHAR(40)   NOT NULL,
    fare_amount              BIGINT        NOT NULL,
    currency                 VARCHAR(3)    NOT NULL DEFAULT 'VND',
    departure_at             TIMESTAMPTZ   NOT NULL,
    expected_arrival_at      TIMESTAMPTZ   NOT NULL,
    booking_cutoff_at        TIMESTAMPTZ   NOT NULL,
    actual_departure_at      TIMESTAMPTZ,
    actual_arrival_at        TIMESTAMPTZ,
    driver_wage              BIGINT        NOT NULL DEFAULT 0,
    status                   VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    sales_status             VARCHAR(20)   NOT NULL DEFAULT 'CLOSED',
    cancelled_at             TIMESTAMPTZ,
    cancellation_reason      VARCHAR(500),
    cancellation_description VARCHAR(2000),
    created_by               UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at               TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT uk_trips_route_trip_code UNIQUE (route_id, trip_code),
    CONSTRAINT ck_trips_fare_positive   CHECK (fare_amount > 0),
    CONSTRAINT ck_trips_wage_non_neg    CHECK (driver_wage >= 0),
    CONSTRAINT ck_trips_schedule        CHECK (
        expected_arrival_at > departure_at AND booking_cutoff_at < departure_at
    ),
    CONSTRAINT ck_trips_actual_schedule CHECK (
        actual_arrival_at IS NULL OR (actual_departure_at IS NOT NULL AND actual_arrival_at >= actual_departure_at)
    ),
    CONSTRAINT ck_trips_status CHECK (
        status IN ('DRAFT', 'SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')
    ),
    CONSTRAINT ck_trips_sales_status CHECK (
        sales_status IN ('CLOSED', 'OPEN')
    ),
    CONSTRAINT ck_trips_cancellation_consistency CHECK (
        (status = 'CANCELLED' AND cancelled_at IS NOT NULL)
        OR (status <> 'CANCELLED' AND cancelled_at IS NULL AND cancellation_reason IS NULL AND cancellation_description IS NULL)
    )
);

CREATE INDEX ix_trips_route_departure ON trips (route_id, departure_at);
CREATE INDEX ix_trips_sales_departure ON trips (sales_status, status, departure_at);

CREATE TABLE trip_vehicle_assignments (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id       UUID         NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    vehicle_id    UUID         NOT NULL REFERENCES vehicles(id) ON DELETE RESTRICT,
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    assigned_by   UUID REFERENCES users(id) ON DELETE SET NULL,
    assigned_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    unassigned_at TIMESTAMPTZ,
    change_reason VARCHAR(500),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_trip_vehicle_assignments_status CHECK (status IN ('ACTIVE', 'REPLACED'))
);

CREATE UNIQUE INDEX uk_trip_vehicle_active
    ON trip_vehicle_assignments (trip_id)
    WHERE status = 'ACTIVE';

CREATE INDEX ix_trip_vehicle_assignments_vehicle
    ON trip_vehicle_assignments (vehicle_id, status);

CREATE TABLE trip_driver_assignments (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id           UUID         NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    driver_profile_id UUID         NOT NULL REFERENCES driver_profiles(id) ON DELETE RESTRICT,
    duty_role         VARCHAR(20)  NOT NULL DEFAULT 'PRIMARY',
    assignment_status VARCHAR(20)  NOT NULL DEFAULT 'ASSIGNED',
    assigned_by       UUID REFERENCES users(id) ON DELETE SET NULL,
    assigned_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    accepted_at       TIMESTAMPTZ,
    rejection_reason  VARCHAR(500),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_trip_driver_duty_role CHECK (duty_role IN ('PRIMARY', 'SECONDARY')),
    CONSTRAINT ck_trip_driver_assignment_status CHECK (assignment_status IN (
        'ASSIGNED', 'ACCEPTED', 'REJECTED', 'PREPARING', 'ARRIVED', 'REPLACED'
    ))
);

CREATE UNIQUE INDEX uk_trip_driver_active_role
    ON trip_driver_assignments (trip_id, duty_role)
    WHERE assignment_status NOT IN ('REJECTED', 'REPLACED');

CREATE INDEX ix_trip_driver_assignments_driver
    ON trip_driver_assignments (driver_profile_id, assignment_status);

CREATE TABLE trip_history_events (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id       UUID          NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    event_type    VARCHAR(32)   NOT NULL,
    occurred_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    actor_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    description   VARCHAR(1000),

    CONSTRAINT ck_trip_history_events_type CHECK (event_type IN (
        'CREATED', 'ASSIGNED', 'PUBLISHED', 'ACCEPTED', 'REJECTED', 'STARTED', 'COMPLETED', 'CANCELLED'
    ))
);

CREATE INDEX ix_trip_history_trip_time ON trip_history_events (trip_id, occurred_at);

CREATE TABLE trip_incidents (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id       UUID          NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    reported_by   UUID          NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    incident_type VARCHAR(30)   NOT NULL,
    description   VARCHAR(2000) NOT NULL,
    status        VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
    opened_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    resolved_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT ck_trip_incidents_type CHECK (incident_type IN (
        'VEHICLE_BREAKDOWN', 'ACCIDENT', 'TRAFFIC', 'PASSENGER', 'PASSENGER_NO_SHOW', 'HEALTH', 'OTHER'
    )),
    CONSTRAINT ck_trip_incidents_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED'))
);

CREATE INDEX ix_trip_incidents_trip_status ON trip_incidents (trip_id, status);
