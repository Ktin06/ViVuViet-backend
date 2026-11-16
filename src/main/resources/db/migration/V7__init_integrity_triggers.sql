-- Cross-table Integrity Triggers (4NF Multi-Tenant & Business Invariants)

-- 1. Ticket seat must belong to the same trip as its booking
CREATE OR REPLACE FUNCTION fn_enforce_ticket_same_trip()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    v_booking_trip_id UUID;
    v_seat_trip_id    UUID;
BEGIN
    SELECT trip_id INTO v_booking_trip_id FROM bookings   WHERE id = NEW.booking_id;
    SELECT trip_id INTO v_seat_trip_id    FROM trip_seats WHERE id = NEW.trip_seat_id;

    IF v_booking_trip_id IS DISTINCT FROM v_seat_trip_id THEN
        RAISE EXCEPTION 'Ticket seat (%) does not belong to booking trip (%)',
            NEW.trip_seat_id, v_booking_trip_id
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_tickets_same_trip
BEFORE INSERT OR UPDATE OF booking_id, trip_seat_id ON tickets
FOR EACH ROW EXECUTE FUNCTION fn_enforce_ticket_same_trip();

-- 2. Assigned vehicle must belong to the same company as the trip's route
CREATE OR REPLACE FUNCTION fn_enforce_vehicle_assignment_company()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    v_trip_company_id    UUID;
    v_vehicle_company_id UUID;
BEGIN
    SELECT r.company_id INTO v_trip_company_id
    FROM trips t JOIN routes r ON r.id = t.route_id
    WHERE t.id = NEW.trip_id;

    SELECT company_id INTO v_vehicle_company_id
    FROM vehicles WHERE id = NEW.vehicle_id;

    IF v_trip_company_id IS DISTINCT FROM v_vehicle_company_id THEN
        RAISE EXCEPTION 'Vehicle (%) does not belong to trip company (%)',
            NEW.vehicle_id, v_trip_company_id
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_trip_vehicle_same_company
BEFORE INSERT OR UPDATE OF trip_id, vehicle_id ON trip_vehicle_assignments
FOR EACH ROW EXECUTE FUNCTION fn_enforce_vehicle_assignment_company();

-- 3. Assigned driver profile must belong to the same company as the trip's route
CREATE OR REPLACE FUNCTION fn_enforce_driver_assignment_company()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    v_trip_company_id   UUID;
    v_driver_company_id UUID;
BEGIN
    SELECT r.company_id INTO v_trip_company_id
    FROM trips t JOIN routes r ON r.id = t.route_id
    WHERE t.id = NEW.trip_id;

    SELECT cm.company_id INTO v_driver_company_id
    FROM driver_profiles dp JOIN company_members cm ON cm.id = dp.membership_id
    WHERE dp.id = NEW.driver_profile_id;

    IF v_trip_company_id IS DISTINCT FROM v_driver_company_id THEN
        RAISE EXCEPTION 'Driver profile (%) does not belong to trip company (%)',
            NEW.driver_profile_id, v_trip_company_id
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_trip_driver_same_company
BEFORE INSERT OR UPDATE OF trip_id, driver_profile_id ON trip_driver_assignments
FOR EACH ROW EXECUTE FUNCTION fn_enforce_driver_assignment_company();

-- 4. Trip code must be unique across all routes of the same bus company
CREATE OR REPLACE FUNCTION fn_enforce_company_unique_trip_code()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    v_company_id UUID;
BEGIN
    SELECT company_id INTO v_company_id FROM routes WHERE id = NEW.route_id;

    IF EXISTS (
        SELECT 1
        FROM trips t
        JOIN routes r ON r.id = t.route_id
        WHERE r.company_id = v_company_id
          AND lower(t.trip_code) = lower(NEW.trip_code)
          AND t.id <> NEW.id
    ) THEN
        RAISE EXCEPTION 'Trip code (%) already exists for company (%)',
            NEW.trip_code, v_company_id
            USING ERRCODE = '23505';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_trips_company_unique_code
BEFORE INSERT OR UPDATE OF route_id, trip_code ON trips
FOR EACH ROW EXECUTE FUNCTION fn_enforce_company_unique_trip_code();

-- 5. A driver (user_id) can only belong to a single bus company and must hold DRIVER role
CREATE OR REPLACE FUNCTION fn_enforce_single_company_driver()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    v_user_id UUID;
BEGIN
    SELECT user_id INTO v_user_id FROM company_members WHERE id = NEW.membership_id;

    IF NOT EXISTS (
        SELECT 1 FROM company_member_roles
        WHERE membership_id = NEW.membership_id AND role = 'DRIVER'
    ) THEN
        RAISE EXCEPTION 'Membership (%) must have DRIVER role before creating driver profile',
            NEW.membership_id
            USING ERRCODE = '23514';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM driver_profiles dp
        JOIN company_members cm ON cm.id = dp.membership_id
        WHERE cm.user_id = v_user_id
          AND dp.id <> NEW.id
    ) THEN
        RAISE EXCEPTION 'User (%) already has a driver profile in another bus company',
            v_user_id
            USING ERRCODE = '23505';
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_driver_profiles_single_company
BEFORE INSERT OR UPDATE OF membership_id ON driver_profiles
FOR EACH ROW EXECUTE FUNCTION fn_enforce_single_company_driver();
