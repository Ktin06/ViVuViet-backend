-- Module 6: Trip Seats, Bookings, Tickets & Cash Collections (4NF)
CREATE TABLE trip_seats (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id    UUID        NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    seat_code  VARCHAR(20) NOT NULL,
    row_no     INTEGER     NOT NULL,
    column_no  INTEGER     NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uk_trip_seats_code     UNIQUE (trip_id, seat_code),
    CONSTRAINT uk_trip_seats_position UNIQUE (trip_id, row_no, column_no),
    CONSTRAINT ck_trip_seats_coords   CHECK (row_no >= 1 AND column_no >= 1)
);

CREATE TABLE bookings (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             UUID         NOT NULL REFERENCES trips(id) ON DELETE RESTRICT,
    customer_user_id    UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    booking_code        VARCHAR(24)  NOT NULL,
    contact_name        VARCHAR(120) NOT NULL,
    contact_phone       VARCHAR(30)  NOT NULL,
    contact_email       VARCHAR(255),
    status              VARCHAR(20)  NOT NULL DEFAULT 'HOLDING',
    hold_expires_at     TIMESTAMPTZ  NOT NULL,
    confirmed_at        TIMESTAMPTZ,
    cancelled_at        TIMESTAMPTZ,
    cancelled_by        UUID REFERENCES users(id) ON DELETE SET NULL,
    cancellation_reason VARCHAR(500),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_bookings_code UNIQUE (booking_code),
    CONSTRAINT ck_bookings_status CHECK (status IN ('HOLDING', 'CONFIRMED', 'CANCELLED', 'EXPIRED'))
);

CREATE INDEX ix_bookings_customer_created ON bookings (customer_user_id, created_at DESC);
CREATE INDEX ix_bookings_trip_status      ON bookings (trip_id, status);
CREATE INDEX ix_bookings_holding_expires  ON bookings (trip_id, hold_expires_at)
    WHERE status = 'HOLDING';

CREATE TABLE tickets (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id            UUID         NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    trip_seat_id          UUID         NOT NULL REFERENCES trip_seats(id) ON DELETE RESTRICT,
    ticket_code           VARCHAR(24)  NOT NULL,
    passenger_name        VARCHAR(120) NOT NULL,
    passenger_phone       VARCHAR(30),
    pickup_address        VARCHAR(500) NOT NULL,
    dropoff_address       VARCHAR(500) NOT NULL,
    fare_amount           BIGINT       NOT NULL,
    status                VARCHAR(20)  NOT NULL DEFAULT 'HOLDING',
    passenger_trip_status VARCHAR(20)  NOT NULL DEFAULT 'WAITING_PICKUP',
    boarded_at            TIMESTAMPTZ,
    completed_at          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_tickets_code UNIQUE (ticket_code),
    CONSTRAINT ck_tickets_fare_positive CHECK (fare_amount > 0),
    CONSTRAINT ck_tickets_status CHECK (status IN ('HOLDING', 'CONFIRMED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT ck_tickets_passenger_status CHECK (
        passenger_trip_status IN ('WAITING_PICKUP', 'PICKED_UP', 'DROPPED_OFF', 'NO_SHOW')
    )
);

-- Anti-double-booking partial unique index
CREATE UNIQUE INDEX uk_tickets_active_seat
    ON tickets (trip_seat_id)
    WHERE status IN ('HOLDING', 'CONFIRMED');

CREATE INDEX ix_tickets_booking ON tickets (booking_id);
CREATE INDEX ix_tickets_seat    ON tickets (trip_seat_id);

CREATE TABLE ticket_collections (
    ticket_id        UUID PRIMARY KEY REFERENCES tickets(id) ON DELETE CASCADE,
    collected_amount BIGINT      NOT NULL,
    collected_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    collected_by     UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,

    CONSTRAINT ck_ticket_collections_amount CHECK (collected_amount >= 0)
);

CREATE INDEX ix_ticket_collections_collector ON ticket_collections (collected_by, collected_at);
