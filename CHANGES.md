# Phase 2 changes: what changed, before/after, and why

This branch turns the NetBeans project from "entities + Hello World" into the full Phase 2 deliverable:
data seeding, the advanced database objects, Flyway migrations (Bonus 1) and EntityManager update/delete (Bonus 2).

Everything was tested on a clean PostgreSQL 17 database:

- the first run applies 3 migrations and seeds the data
- the second run applies nothing and seeds nothing (safe to rerun)
- `database/demo_queries.sql` runs without errors
- the 3 bad inputs (double booking, return before pickup, overpaying) are rejected
- Hibernate-only mode creates the tables itself

## Summary

| File | Status | One-line reason |
|---|---|---|
| `pom.xml` | changed | add Flyway (Bonus 1) |
| `META-INF/persistence.xml` | changed | file was invalid XML; Flyway now owns the schema |
| `CarRentingSystem.java` | changed | was "Hello World"; now runs the whole flow |
| `entity/Car.java` | changed | new `mileage` field to match migration V3 |
| `DataSeeder.java` | new | the team's seeder, **unchanged** |
| `ReservationManager.java` | new | Bonus 2: update and delete with EntityManager |
| `db/migration/V1__initial_schema.sql` | new | tables, keys, CHECK constraints |
| `db/migration/V2__views_functions_procedures_indexes.sql` | new | the team's view, MV, index and PL/pgSQL; `RESERVED` became `CONFIRMED` |
| `db/migration/V3__add_car_mileage.sql` | new | adds a column to a table that has data, without losing any (Bonus 1) |
| `database/demo_queries.sql` | new | queries to run in pgAdmin during the demo |
| `README.md` | new | requirement map, how to run |
| `CHANGES.md` | new | this file |

---

## 1. `pom.xml`

**Before**

```xml
<properties>
    ...
    <exec.mainClass>com.carrental.CarRentingSystem</exec.mainClass>
</properties>
<dependencies>
    <!-- hibernate-core 6.6.41.Final -->
    <!-- postgresql 42.7.4 -->
</dependencies>
```

**After**

```xml
<properties>
    ...
    <exec.mainClass>com.carrental.CarRentingSystem</exec.mainClass>
    <flyway.version>13.15.0</flyway.version>
</properties>
<dependencies>
    <!-- hibernate-core 6.6.41.Final  (unchanged) -->
    <!-- postgresql 42.7.4            (unchanged) -->
    <dependency>
        <groupId>org.flywaydb</groupId>
        <artifactId>flyway-core</artifactId>
        <version>${flyway.version}</version>
    </dependency>
    <dependency>
        <groupId>org.flywaydb</groupId>
        <artifactId>flyway-database-postgresql</artifactId>
        <version>${flyway.version}</version>
    </dependency>
</dependencies>
```

**Why**

- Bonus 1 asks for a migration tool.
- Since Flyway 10, PostgreSQL support is a separate package. Without `flyway-database-postgresql`, Flyway fails with "unsupported database".

---

## 2. `src/main/resources/META-INF/persistence.xml`

**Before**

```xml
/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt ...
 */
/**
 * Author:  Omar Ayman
 * Created: Nov 30, 2026
 */

<?xml version="1.0" encoding="UTF-8"?>
<persistence xmlns="https://jakarta.ee/xml/ns/persistence" version="3.0">
  <persistence-unit name="carRentalPU">
    <properties>
      ... jdbc driver / url / user / password ...
      <property name="hibernate.hbm2ddl.auto" value="update"/>
      ...
```

**After**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<persistence xmlns="https://jakarta.ee/xml/ns/persistence" version="3.0">
  <persistence-unit name="carRentalPU">
    <provider>org.hibernate.jpa.HibernatePersistenceProvider</provider>
    <class>com.carrental.entity.Branch</class>
    <class>com.carrental.entity.Car</class>
    <class>com.carrental.entity.Customer</class>
    <class>com.carrental.entity.Employee</class>
    <class>com.carrental.entity.Reservation</class>
    <class>com.carrental.entity.Payment</class>
    <exclude-unlisted-classes>true</exclude-unlisted-classes>
    <properties>
      ... jdbc driver / url / user / password (unchanged) ...
      <property name="hibernate.hbm2ddl.auto" value="validate"/>
      ...
```

**Why**

1. **The file was broken.** A NetBeans SQL-template comment sat *above* `<?xml ...?>`. An XML file must start with `<?xml`, so Hibernate would fail at startup. It never showed up before because `main()` only printed "Hello World" and never started Hibernate.
2. **The entities are now listed explicitly** instead of relying on Hibernate's classpath scan, so they're found no matter how the app is launched.
3. **`update` became `validate`.**
   - Flyway now creates and changes the tables, and Hibernate only checks that the entities match them.
   - If two tools both change the schema, they end up fighting.
   - Requirement 1 ("Hibernate creates the tables") is still shown by running with `-Dschema.mode=hibernate`, which switches this setting back to `update` at run time. See section 3.

---

## 3. `src/main/java/com/carrental/CarRentingSystem.java`

**Before**

```java
public class CarRentingSystem {
    public static void main(String[] args) {
        System.out.println("Hello World!");
    }
}
```

**After** (shortened; see the file for the full code)

```java
public static void main(String[] args) {
    if (!HIBERNATE_MODE) {
        runMigrations();                      // 1. Flyway: V1, V2, V3
    }
    EntityManagerFactory emf = Persistence.createEntityManagerFactory("carRentalPU", connectionSettings());
    try {
        DataSeeder.seed(emf);                 // 2. sample data (skips if already seeded)
        if (databaseObjectsExist(emf)) {
            refreshBranchRevenue(emf);        // 3. REFRESH MATERIALIZED VIEW CONCURRENTLY
            demoAdvancedObjects(emf);         // 4. print view + MV, call a function
            demoUpdateAndDelete(emf);         // 5. call a procedure, then update/delete (Bonus 2)
        }
    } finally {
        emf.close();
    }
}
```

**Why**

- **Flyway runs before Hibernate starts.** Hibernate's `validate` check needs the tables to exist already.
- **The materialized view is refreshed after seeding.** It stores a saved copy of its results. Flyway creates it while the tables are still empty, so without a refresh it would show zero revenue.
- **The demo can be run again and again.**
  - It creates a reservation with the `create_reservation` procedure, changes a car's rate and changes it back, then deletes that reservation.
  - The seed data ends up exactly as before.
  - Records are looked up by license plate, email, etc., not by hard-coded ids.
- **`emf.close()` is in `finally`**, so the connection pool always shuts down, even after an error.
- **Two run modes:**
  - Default: Flyway owns the schema (Bonus 1).
  - `-Dschema.mode=hibernate`: Flyway is skipped and Hibernate creates the tables (requirement 1).
- **The connection can be changed without editing code:** `-Ddb.url`, `-Ddb.user` and `-Ddb.password` override the defaults. Flyway needs the connection details before the persistence unit exists, so `main()` passes the same values to both.

---

## 4. `src/main/java/com/carrental/entity/Car.java`

**Before**

```java
@Column(nullable = false)
private int seating_capacity;

@ManyToOne
@JoinColumn(name = "branch_id", nullable = false)
private Branch branch;
```

**After**

```java
@Column(nullable = false)
private int seating_capacity;

// added by migration V3__add_car_mileage.sql
@Column(nullable = false)
private int mileage = 0;

@ManyToOne
@JoinColumn(name = "branch_id", nullable = false)
private Branch branch;

// + getMileage() / setMileage(int)
```

**Why**

- Bonus 1 asks for a migration that changes the schema without losing data (V3 adds `car.mileage`).
- With `hbm2ddl.auto=validate`, the entity has to match the table, so the field was added here too.
- Nothing else in the entities changed.

---

## 5. `src/main/java/com/carrental/DataSeeder.java` (new)

**Before:** existed only in the team chat.
**After:** added as is, **with no code changes**.

**Why:** requirement 1 (at least 2 rows per table). It inserts 3 branches, 6 employees, 8 cars, 6 customers, 7 reservations and 8 payments. It already skips itself when the database has data, so running the app twice is safe.

---

## 6. `src/main/java/com/carrental/ReservationManager.java` (new)

**Before:** nothing.

**After:** one class with all the update and delete methods:

| Update | Delete |
|---|---|
| `updateCarDailyRate`, `updateCarStatus`, `updateCarMileage`, `updateCustomerContact`, `updateReservationStatus`, `updatePaymentStatus` | `deletePayment`, `deleteReservation` (removes its payments first), `deleteCustomer` (refuses if the customer has reservations) |

```java
public boolean updateCarDailyRate(int carId, double newRate) {
    return inTransaction(em -> {
        Car car = em.find(Car.class, carId);
        if (car == null) return false;
        car.setDaily_rate(newRate);   // Hibernate saves the change on commit
        return true;
    });
}
```

**Why**

- Bonus 2 asks for "Java methods using EntityManager to update and delete existing records in one class".
- **Updates** use `em.find()` plus a setter. Hibernate notices the change and writes it on commit, so no SQL is needed.
- **Deletes** use `em.remove()`.
- `payment.reservation_id` is `NOT NULL`, so a reservation's payments are removed before the reservation itself.
- A customer with reservations is **not** deleted, so booking history isn't lost.
- Every method runs in its own transaction and rolls back on error.
- Methods return `false` if the record doesn't exist, instead of crashing.

---

## 7. `src/main/resources/db/migration/V1__initial_schema.sql` (new)

**Before:** Hibernate created the tables (`hbm2ddl.auto=update`).

**After:** Flyway creates them from this script.

**Why and how**

- **The tables match the entities exactly**, so Hibernate's `validate` check passes. The script was written by comparing against the DDL Hibernate itself generates:
  - Java `double` → `DOUBLE PRECISION`
  - `String` → `VARCHAR(255)`
  - `phone` → `VARCHAR(11)`
  - keys → `GENERATED BY DEFAULT AS IDENTITY`
- **CHECK constraints from the Phase 1 design were added back** (Hibernate can't generate them from the entities). They use the upper-case values the Java code stores, and are listed below.
- **Constraints have readable names** (`fk_reservation_car`, `uk_customer_email`, ...) instead of Hibernate's random ones (`fk41v6ueo0hiran65w8y1cta2c2`), so error messages are understandable.

The CHECK constraints:

| Table | Rule |
|---|---|
| customer, employee | `char_length(phone) = 11` |
| car | `daily_rate > 0`, `seating_capacity > 0`, status in `AVAILABLE/RENTED/MAINTENANCE` |
| employee | `salary > 0`, an employee can't be their own supervisor |
| reservation | `total_cost >= 0`, `return_date > pickup_date`, status in `PENDING/CONFIRMED/ACTIVE/COMPLETED/CANCELLED` |
| payment | `amount > 0`, method in `CASH/CREDIT_CARD/DEBIT_CARD/ONLINE`, status in `PENDING/PAID/FAILED/REFUNDED` |

---

## 8. `src/main/resources/db/migration/V2__views_functions_procedures_indexes.sql` (new)

The team's SQL from the chat and `plpgsql.sql`, combined into one migration.

| Part | Change |
|---|---|
| `v_reservation_details` (view) | none |
| `mv_branch_revenue` + `idx_mv_branch_revenue` (materialized view) | none |
| `idx_reservation_car` (index) | none |
| 4 functions, 7 procedures, 3 triggers | only the booking-status rename below |

**The booking-status rename (before → after):**

| Where | Before | After |
|---|---|---|
| `is_car_available` | `booking_status IN ('RESERVED', 'ACTIVE')` | `booking_status IN ('CONFIRMED', 'ACTIVE')` |
| `create_reservation` | inserts `'RESERVED'` | inserts `'CONFIRMED'` |
| `pickup_car` | `IF v_status <> 'RESERVED'` | `IF v_status <> 'CONFIRMED'` |
| `complete_reservation` | `NOT IN ('RESERVED', 'ACTIVE')` | `NOT IN ('CONFIRMED', 'ACTIVE')` |
| `cancel_old_reservations` | `WHERE booking_status = 'RESERVED'` | `WHERE booking_status = 'CONFIRMED'` |
| `check_reservation` trigger: overlap check (2 places) | `IN ('RESERVED', 'ACTIVE')` | `IN ('CONFIRMED', 'ACTIVE')` |
| `check_reservation` trigger: status default | `NEW.booking_status := 'RESERVED'` | `NEW.booking_status := 'PENDING'` |

**Why**

- **The team used two different names for the same booking state.**
  - `DataSeeder`, the view demo query (`WHERE booking_status = 'CONFIRMED'`) and the Phase 1 design all use `PENDING / CONFIRMED / ACTIVE / COMPLETED / CANCELLED`.
  - Only `plpgsql.sql` used `RESERVED`.
- **That mismatch caused real bugs:**
  - `is_car_available` ignored `CONFIRMED` bookings, so the seeded Tucson booking (20 to 27 Dec) could be booked a second time.
  - `pickup_car` refused every seeded `CONFIRMED` reservation.
- **The status default became `PENDING`** to match the column default and the Phase 1 design.
- **The index is explained in a comment.** It speeds up `is_car_available()` and the trigger's overlap check, which both look up reservations by `car_id`.
- `EXPLAIN` confirms the planner uses it.

---

## 9. `src/main/resources/db/migration/V3__add_car_mileage.sql` (new)

```sql
ALTER TABLE car ADD COLUMN IF NOT EXISTS mileage INTEGER NOT NULL DEFAULT 0;
ALTER TABLE car ADD CONSTRAINT ck_car_mileage CHECK (mileage >= 0);
```

**Why**

- **Bonus 1: a schema change that keeps existing data.** Existing cars get `mileage = 0` and no rows are lost.
- **`IF NOT EXISTS`** means a database first built in Hibernate-only mode (where Hibernate already added the column) can still be moved to Flyway.

---

## 10. `database/demo_queries.sql` (new)

Queries to run in pgAdmin during the presentation:

- the view and the materialized view, plus a refresh
- `EXPLAIN` showing the index is used
- every function
- every procedure, inside `BEGIN ... ROLLBACK` so the data isn't changed
- 2 commented-out calls that should be rejected (double booking, return before pickup)
- the Flyway history table

**Why it's in `database/` and not `src/main/resources`:** the app never runs it, and everything in `resources` gets packed into the jar.

---

## 11. Not changed (on purpose)

- `Branch`, `Customer`, `Employee`, `Reservation` and `Payment` entities.
- **Phase 1 files** (PDF, ERD, `SQL(Car_Renting_System).sql`). They describe the Phase 1 design and are kept as delivered.
- **Phase 1 vs the code.** The code is the source of truth now. The differences are listed in `README.md` → "Differences from the Phase 1 design":
  - status capitalisation
  - payment method names
  - `manufacture_date` (Phase 1: `manufacturer_date`)
  - `double` instead of `NUMERIC` for money
