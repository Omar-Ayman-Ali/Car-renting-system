# Phase 2 Changes — Per-Member Before & After

> **Full interactive diff on GitHub:** [`main...phase2-database-objects`](https://github.com/Omar-Ayman-Ali/Car-renting-system/compare/main...phase2-database-objects)

This document tracks every change made between each team member's original submission (and the initial `main` branch) and the final integrated `phase2-database-objects` branch.

---

## Team Summary

| Member | Original Deliverable | Final Location in Repo | Summary of Changes |
|---|---|---|---|
| **Ahmed** | `plpgsql.sql` (4 functions, 7 procedures, 3 triggers) | `src/main/resources/db/migration/V2__database_objects.sql` (lines 37–413) | **8 lines changed:** unified booking status `'RESERVED'` → `'CONFIRMED'` (and null default → `'PENDING'`) |
| **Gannah** | `DataSeeder.java` | `src/main/java/com/carrental/DataSeeder.java` | **Zero logic changes:** added to project and wired into `main()`; 20 comment lines stripped during cleanup |
| **Mohamed** | View, Materialized View, Index + test queries | `V2__database_objects.sql` (lines 1–35) & `database/demo_queries.sql` | **Zero SQL logic changes:** combined into `V2`, 1 comment line removed, test queries moved to `demo_queries.sql`, MV refresh automated in Java |
| **Omar** | Bonus 1 (Flyway), Bonus 2 (`EntityManager` CRUD), Entity sync & Integration | `pom.xml`, `persistence.xml`, `CarRentingSystem.java`, `Car.java`, `ReservationManager.java`, `V1` & `V3`, `demo_queries.sql`, `README.md`, `CHANGES.md` | Fixed broken `persistence.xml`, added Flyway migrations (`V1`–`V3`), synced `Car.java` (`mileage`), built `ReservationManager`, wired full app pipeline |

---

## 1. Ahmed — PL/pgSQL Functions, Procedures & Triggers

- **Before:** Standalone `plpgsql.sql` file
- **After:** Integrated into `src/main/resources/db/migration/V2__database_objects.sql` (lines 37–413) so Flyway applies all objects automatically

### What changed (8 lines total)

Only the booking status literal `'RESERVED'` was updated across 6 PL/pgSQL blocks. All 4 functions (`is_car_available`, `calculate_total_cost`, `next_available_car`, `customer_stats`), 7 procedures (`create_reservation`, `pickup_car`, `complete_reservation`, `cancel_reservation`, `record_payment`, `change_daily_rate`, `cancel_old_reservations`), and 3 triggers (`trg_reservation_check`, `trg_car_status`, `trg_payment_check`) kept their original logic unchanged.

```diff
-- 1) is_car_available()
     FROM reservation
     WHERE car_id = p_car_id
-      AND booking_status IN ('RESERVED', 'ACTIVE')
+      AND booking_status IN ('CONFIRMED', 'ACTIVE')
       AND p_from < return_date
       AND p_to > pickup_date;

-- 2) create_reservation()
     INSERT INTO reservation (pickup_date, return_date, total_cost, booking_status,
                              customer_id, car_id, employee_id,
                              pickup_branch_id, return_branch_id)
-    VALUES (p_from, p_to, v_cost, 'RESERVED',
+    VALUES (p_from, p_to, v_cost, 'CONFIRMED',
             p_customer_id, p_car_id, p_employee_id,
             p_pickup_branch_id, p_return_branch_id);

-- 3) pickup_car()
-    IF v_status <> 'RESERVED' THEN
+    IF v_status <> 'CONFIRMED' THEN
         RAISE EXCEPTION 'Reservation % is %', p_reservation_id, v_status;
     END IF;

-- 4) complete_reservation()
-    IF v_status NOT IN ('RESERVED', 'ACTIVE') THEN
+    IF v_status NOT IN ('CONFIRMED', 'ACTIVE') THEN
         RAISE EXCEPTION 'Reservation % is %', p_reservation_id, v_status;
     END IF;

-- 5) cancel_old_reservations()
     FOR r_res IN
         SELECT reservation_id FROM reservation
-        WHERE booking_status = 'RESERVED'
+        WHERE booking_status = 'CONFIRMED'
           AND pickup_date < CURRENT_DATE - p_days

-- 6) check_reservation() trigger function (3 lines)
     IF NEW.booking_status IS NULL THEN
-        NEW.booking_status := 'RESERVED';
+        NEW.booking_status := 'PENDING';
     END IF;
     ...
-    IF NEW.booking_status IN ('RESERVED', 'ACTIVE') THEN
+    IF NEW.booking_status IN ('CONFIRMED', 'ACTIVE') THEN
         SELECT COUNT(*) INTO v_count
         FROM reservation
         WHERE car_id = NEW.car_id
           AND reservation_id <> NEW.reservation_id
-          AND booking_status IN ('RESERVED', 'ACTIVE')
+          AND booking_status IN ('CONFIRMED', 'ACTIVE')
           AND NEW.pickup_date < return_date
           AND NEW.return_date > pickup_date;
```

### Why
- Gannah's `DataSeeder`, Mohamed's view query (`WHERE booking_status = 'CONFIRMED'`), `V1__schema.sql`'s `CHECK` constraint, and the Phase 1 design all use `PENDING / CONFIRMED / ACTIVE / COMPLETED / CANCELLED`.
- Without this fix:
  - `is_car_available` and `trg_reservation_check` ignored seeded `CONFIRMED` bookings, allowing double bookings.
  - `pickup_car` rejected every seeded `CONFIRMED` reservation.
  - `create_reservation` would violate `ck_reservation_status` on insert.
- Changing the null fallback in `check_reservation` from `'RESERVED'` to `'PENDING'` matches the table's column default (`DEFAULT 'PENDING'`).

---

## 2. Gannah — Data Seeding (`DataSeeder.java`)

- **Before:** `DataSeeder.java` shared in team chat
- **After:** `src/main/java/com/carrental/DataSeeder.java`, called automatically from `CarRentingSystem.main()`

### What changed

**No code or data logic was changed.** All 3 branches, 6 employees, 8 cars, 6 customers, 7 reservations, 8 payments, idempotency check (`COUNT(b) FROM Branch`), and transaction handling remain identical. Only the Javadoc and inline comments (20 lines) were removed during the final comment-cleanup commit (`8d80cff`):

```diff
-/**
- * Basic data seeding: inserts some sample rows into every table.
- * Runs only if the branch table is empty, so running the app twice
- * will not create duplicates (or crash on the unique columns).
-
- */
 public class DataSeeder {

     public static void seed(EntityManagerFactory emf) {
         EntityManager em = emf.createEntityManager();

         try {
-            // skip if the database already has data
             Long count = em.createQuery("SELECT COUNT(b) FROM Branch b", Long.class)
                     .getSingleResult();
             ...
-            // ---------- Branches ----------
             Branch cairo = new Branch("Cairo Downtown", "Tahrir Street", "Cairo");
             ...
-            // ---------- Employees (managers first, then staff) ----------
-            // ---------- Cars ----------
-            // ---------- Customers ----------
-            // ---------- Reservations (+ payments) ----------
-            // (plus 6 single-line inline comments on r1..r7 and helper method)
```

---

## 3. Mohamed — View, Materialized View & Index

- **Before:** SQL snippets sent in team chat (`v_reservation_details`, `mv_branch_revenue` + `idx_mv_branch_revenue`, `idx_reservation_car`, plus test `SELECT` and `REFRESH` queries)
- **After:**
  - Object definitions placed at the top of `src/main/resources/db/migration/V2__database_objects.sql` (lines 1–35)
  - Standalone test queries placed in `database/demo_queries.sql` (lines 1–9)
  - `REFRESH MATERIALIZED VIEW CONCURRENTLY mv_branch_revenue` also automated in `CarRentingSystem.java` after seeding

### What changed

**Zero SQL logic changes.** Every `CREATE` statement is identical to Mohamed's submission; only the 1-line SQL comment was stripped in commit `8d80cff`:

```diff
 CREATE OR REPLACE VIEW v_reservation_details AS ...   -- unchanged
 CREATE MATERIALIZED VIEW mv_branch_revenue AS ...     -- unchanged

--- Unique index allows REFRESH ... CONCURRENTLY (no table lock)
 CREATE UNIQUE INDEX idx_mv_branch_revenue
     ON mv_branch_revenue (branch_id);

 CREATE INDEX idx_reservation_car ON reservation (car_id); -- unchanged
```

And his standalone test queries were organized into `database/demo_queries.sql` alongside an `EXPLAIN` check for `idx_reservation_car`:

```diff
+ SELECT * FROM v_reservation_details;
  SELECT * FROM v_reservation_details WHERE booking_status = 'CONFIRMED';

  SELECT * FROM mv_branch_revenue;
  REFRESH MATERIALIZED VIEW CONCURRENTLY mv_branch_revenue;

+ SET enable_seqscan = off;
+ EXPLAIN SELECT * FROM reservation WHERE car_id = 2;
+ RESET enable_seqscan;
```

### Why
- Putting the DDL in `V2__database_objects.sql` guarantees Flyway creates the views and indexes automatically on every fresh database.
- Because Flyway creates `mv_branch_revenue` before `DataSeeder` inserts rows, running `REFRESH MATERIALIZED VIEW CONCURRENTLY mv_branch_revenue` in `CarRentingSystem.java` ensures the materialized view is immediately populated.

---

## 4. JPA Entity Classes (`src/main/java/com/carrental/entity/`)

| Entity Class | Status | Notes |
|---|---|---|
| `Car.java` | **Modified** | Added `mileage` field + getter/setter to match Flyway migration `V3__add_mileage.sql` |
| `Branch.java` | **Unchanged** | Identical to `main` |
| `Customer.java` | **Unchanged** | Identical to `main` |
| `Employee.java` | **Unchanged** | Identical to `main` |
| `Reservation.java` | **Unchanged** | Identical to `main` |
| `Payment.java` | **Unchanged** | Identical to `main` |

### `Car.java` diff

```diff
     @Column(nullable = false)
     private int seating_capacity;

+    @Column(nullable = false)
+    private int mileage = 0;
+
     @ManyToOne
     @JoinColumn(name = "branch_id", nullable = false)
     private Branch branch;
```

```diff
     public void setSeating_capacity(int seating_capacity) {
         this.seating_capacity = seating_capacity;
     }

+    public int getMileage() {
+        return mileage;
+    }
+
+    public void setMileage(int mileage) {
+        this.mileage = mileage;
+    }
+
     public Branch getBranch() {
```

### Why
- Bonus 1 requires a non-destructive schema migration (`V3__add_mileage.sql` adds `car.mileage`).
- Because Hibernate runs with `hibernate.hbm2ddl.auto=validate`, `Car.java` must declare the new column so entity validation succeeds.

---

## 5. Omar — Bonus Features, Integration & Project Organization

### 5.1 `pom.xml` (Bonus 1: Flyway dependencies)

```diff
         <exec.mainClass>com.carrental.CarRentingSystem</exec.mainClass>
+        <flyway.version>13.15.0</flyway.version>
     </properties>
     <dependencies>
         <!-- hibernate-core 6.6.41.Final & postgresql 42.7.4 unchanged -->
+        <dependency>
+            <groupId>org.flywaydb</groupId>
+            <artifactId>flyway-core</artifactId>
+            <version>${flyway.version}</version>
+        </dependency>
+        <dependency>
+            <groupId>org.flywaydb</groupId>
+            <artifactId>flyway-database-postgresql</artifactId>
+            <version>${flyway.version}</version>
+        </dependency>
     </dependencies>
```

- **Why:** Required for Bonus 1. Since Flyway 10, PostgreSQL support lives in the separate `flyway-database-postgresql` artifact.

---

### 5.2 `src/main/resources/META-INF/persistence.xml`

```diff
-/* 
- * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
- * Click nbfs://nbhost/SystemFileSystem/Templates/Other/SQLTemplate.sql to edit this template
- */
-/**
- * Author:  Omar Ayman
- * Created: Nov 30, 2026
- */
-
 <?xml version="1.0" encoding="UTF-8"?>
-<persistence xmlns="https://jakarta.ee/xml/ns/persistence" version="3.0">
-  <persistence-unit name="carRentalPU">
+<persistence version="3.1" xmlns="https://jakarta.ee/xml/ns/persistence" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="https://jakarta.ee/xml/ns/persistence https://jakarta.ee/xml/ns/persistence/persistence_3_1.xsd">
+  <persistence-unit name="carRentalPU" transaction-type="RESOURCE_LOCAL">
+    <provider>org.hibernate.jpa.HibernatePersistenceProvider</provider>
+    <class>com.carrental.entity.Branch</class>
+    <class>com.carrental.entity.Car</class>
+    <class>com.carrental.entity.Customer</class>
+    <class>com.carrental.entity.Employee</class>
+    <class>com.carrental.entity.Reservation</class>
+    <class>com.carrental.entity.Payment</class>
     <properties>
-      <property name="jakarta.persistence.jdbc.driver" value="org.postgresql.Driver"/>
       <property name="jakarta.persistence.jdbc.url" value="jdbc:postgresql://localhost:5432/car_rental"/>
       <property name="jakarta.persistence.jdbc.user" value="postgres"/>
+      <property name="jakarta.persistence.jdbc.driver" value="org.postgresql.Driver"/>
       <property name="jakarta.persistence.jdbc.password" value="postgres"/>
+      <property name="hibernate.cache.provider_class" value="org.hibernate.cache.NoCacheProvider"/>
       <property name="hibernate.hbm2ddl.auto" value="update"/>
-      <property name="hibernate.show_sql" value="true"/>
-      <property name="hibernate.format_sql" value="true"/>
     </properties>
   </persistence-unit>
 </persistence>
```

- **Why:**
  1. The NetBeans comment above `<?xml ...?>` made the file invalid XML (Hibernate failed to parse it on startup).
  2. Matches Lab 8 (Slide 39) exactly: JPA `3.1` schema header, `transaction-type="RESOURCE_LOCAL"`, explicit `<provider>` and 6 `<class>` entries, `hibernate.cache.provider_class`, and `hibernate.hbm2ddl.auto=update`.
  3. In Flyway mode (default), `CarRentingSystem.connectionSettings()` switches `hibernate.hbm2ddl.auto` to `validate` at runtime so Flyway owns schema DDL while Hibernate-only mode (`-Dschema.mode=hibernate`) uses `persistence.xml`'s `update` directly.

---

### 5.3 `src/main/java/com/carrental/CarRentingSystem.java`

```diff
 public class CarRentingSystem {
+    private static final String DB_URL = System.getProperty("db.url", "jdbc:postgresql://localhost:5432/car_rental");
+    private static final String DB_USER = System.getProperty("db.user", "postgres");
+    private static final String DB_PASSWORD = System.getProperty("db.password", "postgres");
+    private static final boolean HIBERNATE_MODE = "hibernate".equalsIgnoreCase(System.getProperty("schema.mode"));

     public static void main(String[] args) {
-        System.out.println("Hello World!");
+        if (!HIBERNATE_MODE) {
+            runMigrations();
+        }
+        EntityManagerFactory emf = Persistence.createEntityManagerFactory("carRentalPU", connectionSettings());
+        try {
+            DataSeeder.seed(emf);
+            if (databaseObjectsExist(emf)) {
+                refreshBranchRevenue(emf);
+            } else {
+                System.out.println("Views/functions not found. Run V2__database_objects.sql "
+                        + "in pgAdmin, or start the app without -Dschema.mode=hibernate.");
+            }
+        } finally {
+            emf.close();
+        }
     }
 }
```

- **Why:** Connects every member's work into a single clean, repeatable startup flow: Flyway (`V1`–`V3`) → Hibernate validation → `DataSeeder` → materialized view refresh → clean shutdown (`emf.close()`). Views, functions, and procedures are demonstrated cleanly in pgAdmin via `database/demo_queries.sql`, and Bonus 2 CRUD lives in `ReservationManager`.

---

### 5.4 New Files Created by Omar

| File | Purpose |
|---|---|
| `src/main/java/com/carrental/ReservationManager.java` | **Bonus 2:** Single class with plain Lab 8-style `EntityManager` update/delete methods (no lambdas): `updateCarDailyRate`, `updateCarMileage`, `updateReservationStatus`, `deletePayment`, and `deleteReservation` (removes child payments first). |
| `src/main/resources/db/migration/V1__schema.sql` | **Bonus 1 (baseline schema):** Creates all 6 tables matching the JPA entities (`DOUBLE PRECISION`, `VARCHAR(11)` phones, identity keys) with readable constraint names (`uk_*`, `fk_*`, `ck_*`) and Phase 1 `CHECK` constraints. |
| `src/main/resources/db/migration/V3__add_mileage.sql` | **Bonus 1 (schema evolution):** Adds `car.mileage INTEGER NOT NULL DEFAULT 0` (`IF NOT EXISTS`) and `ck_car_mileage CHECK (mileage >= 0)` without losing existing rows. |
| `database/demo_queries.sql` | pgAdmin presentation script covering views, MV refresh, `EXPLAIN` index scan, all 4 functions, rollback-wrapped procedure calls, and `flyway_schema_history`. |
| `README.md` | Requirement map, project layout, setup & run instructions (Flyway vs. Hibernate-only mode), and Phase 1 vs. Phase 2 differences. |
| `CHANGES.md` | This per-member before/after changelog. |

---

## Commit History & Verification

### Commits (`main` → `phase2-database-objects`)
1. `9c4840a` — Core Phase 2 integration (Flyway `V1`–`V3`, `DataSeeder`, `ReservationManager`, `CarRentingSystem`, `Car.mileage`, `demo_queries.sql`, `README.md`, `CHANGES.md`)
2. `d39d215` — Shortened Flyway migration filenames (`V1__schema.sql`, `V2__database_objects.sql`, `V3__add_mileage.sql`)
3. `8d80cff` — Removed inline/header comments across Java, XML, and SQL files

### Verified on PostgreSQL 17
- First run applies `V1`–`V3`, passes Hibernate `validate`, seeds all 6 tables, refreshes `mv_branch_revenue`, and completes the repeatable demo.
- Second run applies `0` migrations, skips seeding, and leaves data unchanged.
- Invalid inputs (double booking, `return_date <= pickup_date`, overpayment) are rejected by constraints/triggers.
- `database/demo_queries.sql` runs cleanly without errors.
- `-Dschema.mode=hibernate` creates tables via Hibernate on an empty database and gracefully reports missing `V2` objects.
