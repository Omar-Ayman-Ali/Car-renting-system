package com.carrental;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.HashMap;
import java.util.Map;
import org.flywaydb.core.Flyway;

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
            } else {
                System.out.println("Views/functions not found. Run V2__database_objects.sql "
                        + "in pgAdmin, or start the app without -Dschema.mode=hibernate.");
            }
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

    private static Map<String, Object> connectionSettings() {
        Map<String, Object> settings = new HashMap<>();
        settings.put("jakarta.persistence.jdbc.url", DB_URL);
        settings.put("jakarta.persistence.jdbc.user", DB_USER);
        settings.put("jakarta.persistence.jdbc.password", DB_PASSWORD);
        if (!HIBERNATE_MODE) {
            settings.put("hibernate.hbm2ddl.auto", "validate");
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
