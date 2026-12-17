package com.carrental;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.flywaydb.core.Flyway;

public class CarRentingSystem {

    private static final String DB_URL = "jdbc:postgresql://localhost:5432/car_rental";
    private static final String DB_USER = "postgres";
    private static final String DB_PASSWORD = "postgres";

    public static void main(String[] args) {
        runMigrations();

        EntityManagerFactory emf = Persistence.createEntityManagerFactory("carRentalPU");
        try {
            DataSeeder.seed(emf);
            refreshBranchRevenue(emf);
        } finally {
            emf.close();
        }
    }

    private static void runMigrations() {
        Flyway flyway = Flyway.configure()
                .dataSource(DB_URL, DB_USER, DB_PASSWORD)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();
        int applied = flyway.migrate().migrationsExecuted;
        System.out.println("Flyway: " + applied + " migration(s) applied.");
    }

    private static void refreshBranchRevenue(EntityManagerFactory emf) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("REFRESH MATERIALIZED VIEW CONCURRENTLY mv_branch_revenue").executeUpdate();
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.out.println("Refresh failed: " + e.getMessage());
        } finally {
            em.close();
        }
    }
}
