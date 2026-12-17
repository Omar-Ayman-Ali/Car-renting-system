-- Demo / test queries for the Phase 2 database objects.
-- Run in pgAdmin (or psql) against car_rental AFTER the app has run once
-- (Flyway creates the objects, DataSeeder inserts the data).
-- This file is not executed by the application.


-- ---------------------------------------------------------------------
-- View
-- ---------------------------------------------------------------------
SELECT * FROM v_reservation_details;
SELECT * FROM v_reservation_details WHERE booking_status = 'CONFIRMED';


-- ---------------------------------------------------------------------
-- Materialized view (snapshot: refresh after data changes)
-- ---------------------------------------------------------------------
SELECT * FROM mv_branch_revenue;
REFRESH MATERIALIZED VIEW CONCURRENTLY mv_branch_revenue;


-- ---------------------------------------------------------------------
-- Index: the planner should use idx_reservation_car
-- (on a tiny table PostgreSQL may still pick a seq scan; the SET forces the index for the demo)
-- ---------------------------------------------------------------------
SET enable_seqscan = off;
EXPLAIN SELECT * FROM reservation WHERE car_id = 2;
RESET enable_seqscan;


-- ---------------------------------------------------------------------
-- Functions (return a value)
-- ---------------------------------------------------------------------
SELECT is_car_available(4, DATE '2026-12-22', DATE '2026-12-24');   -- false: CONFIRMED booking
SELECT is_car_available(6, DATE '2027-03-01', DATE '2027-03-05');   -- true
SELECT calculate_total_cost(1, DATE '2027-03-01', DATE '2027-03-05');
SELECT next_available_car(1, DATE '2027-03-01', DATE '2027-03-05');
SELECT * FROM customer_stats(1);


-- ---------------------------------------------------------------------
-- Procedures (run as a whole block; ROLLBACK leaves the seed data unchanged)
-- ---------------------------------------------------------------------
BEGIN;
CALL create_reservation(2, 6, 6, 3, 3, DATE '2027-03-01', DATE '2027-03-05');
SELECT * FROM v_reservation_details ORDER BY reservation_id DESC LIMIT 1;

-- CALL arguments cannot be subqueries, so use the new id inside a DO block
DO $$
DECLARE
    v_id INT;
BEGIN
    SELECT MAX(reservation_id) INTO v_id FROM reservation;
    CALL record_payment(v_id, 500, 'CASH');
    CALL pickup_car(v_id);            -- car becomes RENTED (trigger)
    CALL complete_reservation(v_id);  -- car becomes AVAILABLE (trigger)
END $$;
SELECT * FROM payment ORDER BY payment_id DESC LIMIT 1;

CALL change_daily_rate(6, 650);
CALL cancel_old_reservations(7);
ROLLBACK;


-- ---------------------------------------------------------------------
-- Validation (procedure + trigger checks): uncomment one at a time, each should fail
-- ---------------------------------------------------------------------
-- overlaps the CONFIRMED booking of car 4 (2026-12-20 .. 2026-12-27)
-- CALL create_reservation(1, 4, 5, 2, 2, DATE '2026-12-22', DATE '2026-12-24');
-- return date before pickup date
-- CALL create_reservation(1, 6, 6, 3, 3, DATE '2027-03-05', DATE '2027-03-01');


-- ---------------------------------------------------------------------
-- Flyway history
-- ---------------------------------------------------------------------
SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank;
