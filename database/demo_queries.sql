SELECT * FROM v_reservation_details;
SELECT * FROM v_reservation_details WHERE booking_status = 'CONFIRMED';

SELECT * FROM mv_branch_revenue;
REFRESH MATERIALIZED VIEW CONCURRENTLY mv_branch_revenue;

SET enable_seqscan = off;
EXPLAIN SELECT * FROM reservation WHERE car_id = 2;
RESET enable_seqscan;

SELECT is_car_available(4, DATE '2026-12-22', DATE '2026-12-24');
SELECT is_car_available(6, DATE '2027-03-01', DATE '2027-03-05');
SELECT calculate_total_cost(1, DATE '2027-03-01', DATE '2027-03-05');
SELECT next_available_car(1, DATE '2027-03-01', DATE '2027-03-05');
SELECT * FROM customer_stats(1);

BEGIN;
CALL create_reservation(2, 6, 6, 3, 3, DATE '2027-03-01', DATE '2027-03-05');
SELECT * FROM v_reservation_details ORDER BY reservation_id DESC LIMIT 1;

DO $$
DECLARE
    v_id INT;
BEGIN
    SELECT MAX(reservation_id) INTO v_id FROM reservation;
    CALL record_payment(v_id, 500, 'CASH');
    CALL pickup_car(v_id);
    CALL complete_reservation(v_id);
END $$;
SELECT * FROM payment ORDER BY payment_id DESC LIMIT 1;

CALL change_daily_rate(6, 650);
CALL cancel_old_reservations(7);
ROLLBACK;

SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank;
