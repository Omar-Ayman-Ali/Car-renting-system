-- V2: advanced database objects (views, materialized view, indexes, PL/pgSQL).
-- Booking life cycle: PENDING -> CONFIRMED -> ACTIVE -> COMPLETED, or CANCELLED.
-- A car counts as booked while its reservation is CONFIRMED or ACTIVE.


-- =====================================================================
-- View: hides the five joins needed to read a reservation
-- =====================================================================
CREATE OR REPLACE VIEW v_reservation_details AS
SELECT r.reservation_id,
       c.customer_id,
       c.first_name || ' ' || c.last_name AS customer_name,
       car.car_id,
       car.car_model,
       car.license_plate,
       e.first_name || ' ' || e.last_name AS employee_name,
       pb.branch_name                    AS pickup_branch,
       rb.branch_name                    AS return_branch,
       r.pickup_date,
       r.return_date,
       r.total_cost,
       r.booking_status
FROM reservation r
JOIN customer c ON c.customer_id = r.customer_id
JOIN car          ON car.car_id    = r.car_id
JOIN employee e ON e.employee_id = r.employee_id
JOIN branch pb ON pb.branch_id  = r.pickup_branch_id
JOIN branch rb ON rb.branch_id  = r.return_branch_id;


-- =====================================================================
-- Materialized view: revenue report per pickup branch
-- (a stored snapshot: run REFRESH MATERIALIZED VIEW after data changes)
-- =====================================================================
CREATE MATERIALIZED VIEW mv_branch_revenue AS
SELECT b.branch_id,
       b.branch_name,
       COUNT(r.reservation_id)       AS total_reservations,
       COALESCE(SUM(r.total_cost), 0) AS total_revenue,
       COALESCE(AVG(r.total_cost), 0) AS avg_reservation_cost
FROM branch b
LEFT JOIN reservation r ON r.pickup_branch_id = b.branch_id
GROUP BY b.branch_id, b.branch_name;

-- Unique index allows REFRESH ... CONCURRENTLY (no table lock)
CREATE UNIQUE INDEX idx_mv_branch_revenue
    ON mv_branch_revenue (branch_id);


-- =====================================================================
-- Index: speeds up "reservations of this car" lookups, used by
-- is_car_available() and the overlap check in the reservation trigger
-- =====================================================================
CREATE INDEX idx_reservation_car ON reservation (car_id);


-- =====================================================================
-- PL/pgSQL: functions, procedures, triggers
-- =====================================================================
CREATE OR REPLACE FUNCTION is_car_available(p_car_id INT, p_from DATE, p_to DATE)
RETURNS BOOLEAN
LANGUAGE plpgsql
AS $$
DECLARE
    v_count INT;
BEGIN
    SELECT COUNT(*) INTO v_count
    FROM reservation
    WHERE car_id = p_car_id
      AND booking_status IN ('CONFIRMED', 'ACTIVE')
      AND p_from < return_date
      AND p_to > pickup_date;

    RETURN v_count = 0;
END;
$$;


CREATE OR REPLACE FUNCTION calculate_total_cost(p_car_id INT, p_from DATE, p_to DATE)
RETURNS NUMERIC
LANGUAGE plpgsql
AS $$
DECLARE
    v_rate car.daily_rate%TYPE;
    v_days INT;
BEGIN
    SELECT daily_rate INTO v_rate FROM car WHERE car_id = p_car_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Car % not found', p_car_id;
    END IF;

    v_days := p_to - p_from;

    IF v_days <= 0 THEN
        RAISE EXCEPTION 'Return date must be after pickup date';
    END IF;

    RETURN ROUND(v_days * v_rate::NUMERIC, 2);
END;
$$;


CREATE OR REPLACE FUNCTION next_available_car(p_branch_id INT, p_from DATE, p_to DATE)
RETURNS INT
LANGUAGE plpgsql
AS $$
DECLARE
    c_cars CURSOR FOR
        SELECT car_id FROM car
        WHERE branch_id = p_branch_id AND status = 'AVAILABLE'
        ORDER BY daily_rate;
    r_car RECORD;
BEGIN
    OPEN c_cars;

    LOOP
        FETCH c_cars INTO r_car;
        EXIT WHEN NOT FOUND;

        IF is_car_available(r_car.car_id, p_from, p_to) THEN
            CLOSE c_cars;
            RETURN r_car.car_id;
        END IF;
    END LOOP;

    CLOSE c_cars;
    RETURN NULL;
END;
$$;


CREATE OR REPLACE FUNCTION customer_stats(
    p_customer_id INT,
    OUT o_name TEXT,
    OUT o_count INT,
    OUT o_total NUMERIC
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_customer customer%ROWTYPE;
BEGIN
    SELECT * INTO v_customer FROM customer WHERE customer_id = p_customer_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Customer % not found', p_customer_id;
    END IF;

    o_name := v_customer.first_name || ' ' || v_customer.last_name;

    SELECT COUNT(DISTINCT r.reservation_id), COALESCE(SUM(p.amount), 0)::NUMERIC
    INTO o_count, o_total
    FROM reservation r
    LEFT JOIN payment p ON p.reservation_id = r.reservation_id AND p.payment_status = 'PAID'
    WHERE r.customer_id = p_customer_id;
END;
$$;


CREATE OR REPLACE PROCEDURE create_reservation(
    p_customer_id INT,
    p_car_id INT,
    p_employee_id INT,
    p_pickup_branch_id INT,
    p_return_branch_id INT,
    p_from DATE,
    p_to DATE
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_status car.status%TYPE;
    v_cost NUMERIC;
BEGIN
    SELECT status INTO v_status FROM car WHERE car_id = p_car_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Car % not found', p_car_id;
    END IF;

    IF v_status = 'MAINTENANCE' THEN
        RAISE EXCEPTION 'Car % is under maintenance', p_car_id;
    END IF;

    IF NOT is_car_available(p_car_id, p_from, p_to) THEN
        RAISE EXCEPTION 'Car % is already booked in this period', p_car_id;
    END IF;

    v_cost := calculate_total_cost(p_car_id, p_from, p_to);

    INSERT INTO reservation (pickup_date, return_date, total_cost, booking_status,
                             customer_id, car_id, employee_id,
                             pickup_branch_id, return_branch_id)
    VALUES (p_from, p_to, v_cost, 'CONFIRMED',
            p_customer_id, p_car_id, p_employee_id,
            p_pickup_branch_id, p_return_branch_id);

    RAISE NOTICE 'Reservation created, total cost = %', v_cost;
END;
$$;


CREATE OR REPLACE PROCEDURE pickup_car(p_reservation_id INT)
LANGUAGE plpgsql
AS $$
DECLARE
    v_status reservation.booking_status%TYPE;
BEGIN
    SELECT booking_status INTO v_status
    FROM reservation WHERE reservation_id = p_reservation_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Reservation % not found', p_reservation_id;
    END IF;

    IF v_status <> 'CONFIRMED' THEN
        RAISE EXCEPTION 'Reservation % is %', p_reservation_id, v_status;
    END IF;

    UPDATE reservation SET booking_status = 'ACTIVE'
    WHERE reservation_id = p_reservation_id;
END;
$$;


CREATE OR REPLACE PROCEDURE complete_reservation(p_reservation_id INT)
LANGUAGE plpgsql
AS $$
DECLARE
    v_status reservation.booking_status%TYPE;
BEGIN
    SELECT booking_status INTO v_status
    FROM reservation WHERE reservation_id = p_reservation_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Reservation % not found', p_reservation_id;
    END IF;

    IF v_status NOT IN ('CONFIRMED', 'ACTIVE') THEN
        RAISE EXCEPTION 'Reservation % is %', p_reservation_id, v_status;
    END IF;

    UPDATE reservation SET booking_status = 'COMPLETED'
    WHERE reservation_id = p_reservation_id;
END;
$$;


CREATE OR REPLACE PROCEDURE cancel_reservation(p_reservation_id INT)
LANGUAGE plpgsql
AS $$
DECLARE
    v_status reservation.booking_status%TYPE;
BEGIN
    SELECT booking_status INTO v_status
    FROM reservation WHERE reservation_id = p_reservation_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Reservation % not found', p_reservation_id;
    END IF;

    IF v_status IN ('COMPLETED', 'CANCELLED') THEN
        RAISE EXCEPTION 'Reservation % is already %', p_reservation_id, v_status;
    END IF;

    UPDATE reservation SET booking_status = 'CANCELLED'
    WHERE reservation_id = p_reservation_id;
END;
$$;


CREATE OR REPLACE PROCEDURE record_payment(
    p_reservation_id INT,
    p_amount NUMERIC,
    p_method TEXT
)
LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO payment (reservation_id, amount, payment_date, payment_method, payment_status)
    VALUES (p_reservation_id, p_amount, CURRENT_DATE, p_method, 'PAID');
END;
$$;


CREATE OR REPLACE PROCEDURE change_daily_rate(p_car_id INT, p_rate NUMERIC)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_rate <= 0 THEN
        RAISE EXCEPTION 'Rate must be positive';
    END IF;

    UPDATE car SET daily_rate = p_rate WHERE car_id = p_car_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Car % not found', p_car_id;
    END IF;
END;
$$;


CREATE OR REPLACE PROCEDURE cancel_old_reservations(p_days INT DEFAULT 7)
LANGUAGE plpgsql
AS $$
DECLARE
    r_res RECORD;
    v_count INT := 0;
BEGIN
    FOR r_res IN
        SELECT reservation_id FROM reservation
        WHERE booking_status = 'CONFIRMED'
          AND pickup_date < CURRENT_DATE - p_days
    LOOP
        CALL cancel_reservation(r_res.reservation_id);
        v_count := v_count + 1;
    END LOOP;

    RAISE NOTICE 'Cancelled % reservations', v_count;
END;
$$;


CREATE OR REPLACE FUNCTION check_reservation()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_rate NUMERIC;
    v_count INT;
BEGIN
    IF NEW.booking_status IS NULL THEN
        NEW.booking_status := 'PENDING';
    END IF;

    IF NEW.return_date <= NEW.pickup_date THEN
        RAISE EXCEPTION 'Return date must be after pickup date';
    END IF;

    IF NEW.total_cost IS NULL OR NEW.total_cost <= 0 THEN
        SELECT daily_rate::NUMERIC INTO v_rate FROM car WHERE car_id = NEW.car_id;
        NEW.total_cost := ROUND((NEW.return_date - NEW.pickup_date) * v_rate, 2)::DOUBLE PRECISION;
    END IF;

    IF NEW.booking_status IN ('CONFIRMED', 'ACTIVE') THEN
        SELECT COUNT(*) INTO v_count
        FROM reservation
        WHERE car_id = NEW.car_id
          AND reservation_id <> NEW.reservation_id
          AND booking_status IN ('CONFIRMED', 'ACTIVE')
          AND NEW.pickup_date < return_date
          AND NEW.return_date > pickup_date;

        IF v_count > 0 THEN
            RAISE EXCEPTION 'Car % is already booked in this period', NEW.car_id;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_reservation_check ON reservation;
CREATE TRIGGER trg_reservation_check
BEFORE INSERT OR UPDATE ON reservation
FOR EACH ROW
EXECUTE FUNCTION check_reservation();


CREATE OR REPLACE FUNCTION sync_car_status()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.booking_status = 'ACTIVE' THEN
        UPDATE car SET status = 'RENTED' WHERE car_id = NEW.car_id;
    ELSIF NEW.booking_status IN ('COMPLETED', 'CANCELLED') THEN
        UPDATE car SET status = 'AVAILABLE' WHERE car_id = NEW.car_id;
    END IF;

    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_car_status ON reservation;
CREATE TRIGGER trg_car_status
AFTER INSERT OR UPDATE ON reservation
FOR EACH ROW
EXECUTE FUNCTION sync_car_status();


CREATE OR REPLACE FUNCTION check_payment()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_total NUMERIC;
    v_paid NUMERIC;
BEGIN
    IF NEW.payment_status IS NULL THEN
        NEW.payment_status := 'PENDING';
    END IF;

    IF NEW.payment_date IS NULL THEN
        NEW.payment_date := CURRENT_DATE;
    END IF;

    IF NEW.amount <= 0 THEN
        RAISE EXCEPTION 'Amount must be positive';
    END IF;

    SELECT total_cost::NUMERIC INTO v_total
    FROM reservation WHERE reservation_id = NEW.reservation_id;

    IF NEW.payment_status = 'PAID' THEN
        SELECT COALESCE(SUM(amount), 0)::NUMERIC INTO v_paid
        FROM payment
        WHERE reservation_id = NEW.reservation_id
          AND payment_status = 'PAID'
          AND payment_id <> NEW.payment_id;

        IF v_paid + NEW.amount > v_total THEN
            RAISE EXCEPTION 'Payment exceeds the reservation total';
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_payment_check ON payment;
CREATE TRIGGER trg_payment_check
BEFORE INSERT OR UPDATE ON payment
FOR EACH ROW
EXECUTE FUNCTION check_payment();
