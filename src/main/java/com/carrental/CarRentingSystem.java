package com.carrental;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;

/**
 * Entry point.
 *
 * Default run (Flyway mode):
 *   1. Flyway applies db/migration (tables, views, functions, procedures, indexes, column updates)
 *   2. Hibernate starts and validates the entities against that schema
 *   3. DataSeeder inserts sample rows (only if the database is empty)
 *   4. The materialized view is refreshed so it includes the seeded rows
 *   5. Short demo of the view, materialized view, function, procedure, update and delete
 *
 * Hibernate-only run (-Dschema.mode=hibernate):
 *   Flyway is skipped and Hibernate creates the tables itself (hbm2ddl.auto=update).
 *   Views, functions and procedures then come from running
 *   src/main/resources/db/migration/V2__views_functions_procedures_indexes.sql by hand.
 *
 * Connection settings can be overridden with -Ddb.url, -Ddb.user and -Ddb.password.
 *
 * @author Omar Ayman
 */
public class CarRentingSystem {

    private static final String DB_URL = System.getProperty("db.url", "jdbc:postgresql://localhost:5432/car_rental");
    private static final String DB_USER = System.getProperty("db.user", "postgres");
    private static final String DB_PASSWORD = System.getProperty("db.password", "postgres");
    private static final boolean HIBERNATE_MODE = "hibernate".equalsIgnoreCase(System.getProperty("schema.mode"));

    public static void main(String[] args) {
        if (!HIBERNATE_MODE) {
            runMigrations();
        }

        EntityManagerFactory emf = Persistence.createEntityManagerFactory("carRentalPU", connectionSettings());
        try {
            DataSeeder.seed(emf);

            if (databaseObjectsExist(emf)) {
                refreshBranchRevenue(emf);
                demoAdvancedObjects(emf);
                demoUpdateAndDelete(emf);
            } else {
                System.out.println("Views/functions not found. Run V2__views_functions_procedures_indexes.sql "
                        + "in pgAdmin, or start the app without -Dschema.mode=hibernate.");
            }
        } finally {
            emf.close();
        }
    }

    // ------------------------------------------------------------------ setup

    private static void runMigrations() {
        Flyway flyway = Flyway.configure()
                .dataSource(DB_URL, DB_USER, DB_PASSWORD)
                .locations("classpath:db/migration")
                // a database whose tables were already created by Hibernate is treated as V1
                .baselineOnMigrate(true)
                .load();
        int applied = flyway.migrate().migrationsExecuted;
        System.out.println("Flyway: " + applied + " migration(s) applied.");
    }

    private static Map<String, Object> connectionSettings() {
        Map<String, Object> settings = new HashMap<>();
        settings.put("jakarta.persistence.jdbc.url", DB_URL);
        settings.put("jakarta.persistence.jdbc.user", DB_USER);
        settings.put("jakarta.persistence.jdbc.password", DB_PASSWORD);
        if (HIBERNATE_MODE) {
            settings.put("hibernate.hbm2ddl.auto", "update");
        }
        return settings;
    }

    private static boolean databaseObjectsExist(EntityManagerFactory emf) {
        EntityManager em = emf.createEntityManager();
        try {
            Object mv = em.createNativeQuery("SELECT to_regclass('mv_branch_revenue')::text").getSingleResult();
            return mv != null;
        } finally {
            em.close();
        }
    }

    /** The materialized view stores a snapshot, so refresh it after new data is inserted. */
    private static void refreshBranchRevenue(EntityManagerFactory emf) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("REFRESH MATERIALIZED VIEW CONCURRENTLY mv_branch_revenue").executeUpdate();
            em.getTransaction().commit();
        } finally {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            em.close();
        }
    }

    // ------------------------------------------------------------------ demos

    @SuppressWarnings("unchecked")
    private static void demoAdvancedObjects(EntityManagerFactory emf) {
        EntityManager em = emf.createEntityManager();
        try {
            System.out.println("\n=== View: v_reservation_details ===");
            List<Object[]> reservations = em.createNativeQuery(
                    "SELECT reservation_id, customer_name, car_model, pickup_branch, return_branch, booking_status "
                    + "FROM v_reservation_details ORDER BY reservation_id").getResultList();
            for (Object[] row : reservations) {
                System.out.printf("#%s  %-16s %-10s %-20s -> %-20s %s%n", row);
            }

            System.out.println("\n=== Materialized view: mv_branch_revenue ===");
            List<Object[]> revenue = em.createNativeQuery(
                    "SELECT branch_name, total_reservations, total_revenue, avg_reservation_cost "
                    + "FROM mv_branch_revenue ORDER BY branch_id").getResultList();
            for (Object[] row : revenue) {
                System.out.printf("%-20s reservations=%s revenue=%s avg=%s%n", row);
            }

            Integer carId = carIdByPlate(em, "PQR 1122");
            Object cost = em.createNativeQuery("SELECT calculate_total_cost(?1, ?2, ?3)")
                    .setParameter(1, carId)
                    .setParameter(2, LocalDate.of(2027, 2, 1))
                    .setParameter(3, LocalDate.of(2027, 2, 4))
                    .getSingleResult();
            System.out.println("\n=== Function: calculate_total_cost(car " + carId + ", 3 days) = " + cost);
        } finally {
            em.close();
        }
    }

    /** Creates a reservation with the stored procedure, then updates and deletes records with EntityManager. */
    private static void demoUpdateAndDelete(EntityManagerFactory emf) {
        ReservationManager manager = new ReservationManager(emf);
        LocalDate from = LocalDate.of(2027, 2, 1);
        LocalDate to = LocalDate.of(2027, 2, 4);

        EntityManager em = emf.createEntityManager();
        Integer carId;
        Integer reservationId;
        try {
            carId = carIdByPlate(em, "PQR 1122");
            Integer customerId = em.createQuery(
                    "SELECT c.customer_id FROM Customer c WHERE c.driver_license_number = 'DL-100002'", Integer.class)
                    .getSingleResult();
            Integer employeeId = em.createQuery(
                    "SELECT e.employee_id FROM Employee e WHERE e.email = 'hana.tarek@carrental.com'", Integer.class)
                    .getSingleResult();
            Integer branchId = em.createQuery(
                    "SELECT b.branch_id FROM Branch b WHERE b.branch_name = 'Giza Pyramids'", Integer.class)
                    .getSingleResult();

            em.getTransaction().begin();
            em.createNativeQuery("CALL create_reservation(?1, ?2, ?3, ?4, ?5, ?6, ?7)")
                    .setParameter(1, customerId)
                    .setParameter(2, carId)
                    .setParameter(3, employeeId)
                    .setParameter(4, branchId)
                    .setParameter(5, branchId)
                    .setParameter(6, from)
                    .setParameter(7, to)
                    .executeUpdate();
            em.getTransaction().commit();

            reservationId = em.createQuery(
                    "SELECT MAX(r.reservation_id) FROM Reservation r WHERE r.car.car_id = :car AND r.pickup_date = :from",
                    Integer.class)
                    .setParameter("car", carId)
                    .setParameter("from", from)
                    .getSingleResult();
            System.out.println("\n=== Procedure: create_reservation -> reservation #" + reservationId + " ===");
        } finally {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            em.close();
        }

        System.out.println("=== Bonus 2: update and delete with EntityManager ===");
        System.out.println("updateCarDailyRate(" + carId + ", 650) -> " + manager.updateCarDailyRate(carId, 650));
        System.out.println("updateCarDailyRate(" + carId + ", 600) -> " + manager.updateCarDailyRate(carId, 600)
                + " (restored)");
        System.out.println("deleteReservation(" + reservationId + ") -> " + manager.deleteReservation(reservationId));
        System.out.println("deleteReservation(" + reservationId + ") again -> " + manager.deleteReservation(reservationId));
    }

    private static Integer carIdByPlate(EntityManager em, String plate) {
        return em.createQuery("SELECT c.car_id FROM Car c WHERE c.license_plate = :plate", Integer.class)
                .setParameter("plate", plate)
                .getSingleResult();
    }
}
