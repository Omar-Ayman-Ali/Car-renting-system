package com.carrental;

import com.carrental.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Basic data seeding: inserts some sample rows into every table.
 * Runs only if the branch table is empty, so running the app twice
 * will not create duplicates (or crash on the unique columns).

 */
public class DataSeeder {

    public static void seed(EntityManagerFactory emf) {
        EntityManager em = emf.createEntityManager();

        try {
            // skip if the database already has data
            Long count = em.createQuery("SELECT COUNT(b) FROM Branch b", Long.class)
                    .getSingleResult();
            if (count > 0) {
                System.out.println("Seed skipped: database already has data.");
                return;
            }

            em.getTransaction().begin();

            // ---------- Branches ----------
            Branch cairo = new Branch("Cairo Downtown", "Tahrir Street", "Cairo");
            Branch alex = new Branch("Alexandria Corniche", "El Corniche Road", "Alexandria");
            Branch giza = new Branch("Giza Pyramids", "Pyramids Road", "Giza");
            em.persist(cairo);
            em.persist(alex);
            em.persist(giza);

            // ---------- Employees (managers first, then staff) ----------
            Employee mgrCairo = new Employee("Ahmed", "Hassan", "Mahmoud", "ahmed.mahmoud@carrental.com",
                    "01011111111", 15000, "Nasr Street", "Cairo", cairo, null);
            Employee mgrAlex = new Employee("Sara", "Ali", "Ibrahim", "sara.ibrahim@carrental.com",
                    "01022222222", 14000, "Stanley Street", "Alexandria", alex, null);
            Employee mgrGiza = new Employee("Omar", "Khaled", "Fathy", "omar.fathy@carrental.com",
                    "01033333333", 14500, "Faisal Street", "Giza", giza, null);
            em.persist(mgrCairo);
            em.persist(mgrAlex);
            em.persist(mgrGiza);

            Employee emp1 = new Employee("Mona", null, "Samir", "mona.samir@carrental.com",
                    "01044444444", 8000, "Maadi", "Cairo", cairo, mgrCairo);
            Employee emp2 = new Employee("Youssef", "Adel", "Nabil", "youssef.nabil@carrental.com",
                    "01055555555", 8200, "Smouha", "Alexandria", alex, mgrAlex);
            Employee emp3 = new Employee("Hana", null, "Tarek", "hana.tarek@carrental.com",
                    "01066666666", 7800, "Haram", "Giza", giza, mgrGiza);
            em.persist(emp1);
            em.persist(emp2);
            em.persist(emp3);

            // ---------- Cars ----------
            Car car1 = new Car("ABC 1234", "Corolla", "Toyota", LocalDate.of(2022, 3, 15),
                    800, "AVAILABLE", "Sedan", 5, cairo);
            Car car2 = new Car("DEF 5678", "Elantra", "Hyundai", LocalDate.of(2021, 7, 1),
                    750, "RENTED", "Sedan", 5, cairo);
            Car car3 = new Car("GHI 9012", "Qashqai", "Nissan", LocalDate.of(2023, 1, 20),
                    1100, "AVAILABLE", "SUV", 5, alex);
            Car car4 = new Car("JKL 3456", "Tucson", "Hyundai", LocalDate.of(2022, 9, 10),
                    1200, "AVAILABLE", "SUV", 5, alex);
            Car car5 = new Car("MNO 7890", "Hiace", "Toyota", LocalDate.of(2020, 5, 5),
                    1500, "MAINTENANCE", "Van", 12, giza);
            Car car6 = new Car("PQR 1122", "Sunny", "Nissan", LocalDate.of(2023, 6, 30),
                    600, "AVAILABLE", "Economy", 5, giza);
            Car car7 = new Car("STU 3344", "C200", "Mercedes", LocalDate.of(2024, 2, 14),
                    2500, "AVAILABLE", "Luxury", 5, cairo);
            Car car8 = new Car("VWX 5566", "Accent", "Hyundai", LocalDate.of(2021, 11, 25),
                    550, "RENTED", "Economy", 5, giza);
            em.persist(car1);
            em.persist(car2);
            em.persist(car3);
            em.persist(car4);
            em.persist(car5);
            em.persist(car6);
            em.persist(car7);
            em.persist(car8);

            // ---------- Customers ----------
            Customer c1 = new Customer("Mohamed", "Said", "Gamal", "mohamed.gamal@mail.com",
                    "01201111111", "DL-100001", "Abbas El Akkad", "Cairo");
            Customer c2 = new Customer("Nour", null, "Hossam", "nour.hossam@mail.com",
                    "01202222222", "DL-100002", "Sidi Gaber", "Alexandria");
            Customer c3 = new Customer("Karim", "Wael", "Ezzat", "karim.ezzat@mail.com",
                    "01203333333", "DL-100003", "Dokki", "Giza");
            Customer c4 = new Customer("Laila", null, "Mostafa", "laila.mostafa@mail.com",
                    "01204444444", "DL-100004", "Heliopolis", "Cairo");
            Customer c5 = new Customer("Hassan", "Omar", "Zaki", "hassan.zaki@mail.com",
                    "01205555555", "DL-100005", "Miami", "Alexandria");
            Customer c6 = new Customer("Salma", null, "Reda", "salma.reda@mail.com",
                    "01206666666", "DL-100006", "6th October", "Giza");
            em.persist(c1);
            em.persist(c2);
            em.persist(c3);
            em.persist(c4);
            em.persist(c5);
            em.persist(c6);

            // ---------- Reservations (+ payments) ----------
            // finished reservation, paid
            Reservation r1 = reservation("2026-10-01", "2026-10-05", "COMPLETED",
                    c1, car1, emp1, cairo, cairo);
            em.persist(r1);
            em.persist(new Payment(r1, r1.getTotal_cost(), LocalDate.of(2026, 10, 1), "CREDIT_CARD", "PAID"));

            // finished reservation, picked up in one branch and returned in another
            Reservation r2 = reservation("2026-10-10", "2026-10-13", "COMPLETED",
                    c2, car3, emp2, alex, cairo);
            em.persist(r2);
            em.persist(new Payment(r2, r2.getTotal_cost(), LocalDate.of(2026, 10, 10), "CASH", "PAID"));

            // currently active reservation (car is RENTED)
            Reservation r3 = reservation("2026-12-08", "2026-12-14", "ACTIVE",
                    c3, car2, emp1, cairo, cairo);
            em.persist(r3);
            // paid in two parts
            em.persist(new Payment(r3, 2000, LocalDate.of(2026, 12, 8), "CASH", "PAID"));
            em.persist(new Payment(r3, r3.getTotal_cost() - 2000, LocalDate.of(2026, 12, 14), "CREDIT_CARD", "PENDING"));

            // another active one
            Reservation r4 = reservation("2026-12-09", "2026-12-12", "ACTIVE",
                    c4, car8, emp3, giza, giza);
            em.persist(r4);
            em.persist(new Payment(r4, r4.getTotal_cost(), LocalDate.of(2026, 12, 9), "CASH", "PAID"));

            // future reservations
            Reservation r5 = reservation("2026-12-20", "2026-12-27", "CONFIRMED",
                    c5, car4, emp2, alex, alex);
            em.persist(r5);
            em.persist(new Payment(r5, 1000, LocalDate.of(2026, 12, 10), "DEBIT_CARD", "PAID"));

            Reservation r6 = reservation("2027-01-05", "2027-01-08", "PENDING",
                    c6, car7, emp1, cairo, cairo);
            em.persist(r6);
            em.persist(new Payment(r6, r6.getTotal_cost(), null, "CREDIT_CARD", "PENDING"));

            // cancelled reservation, payment refunded
            Reservation r7 = reservation("2026-11-15", "2026-11-18", "CANCELLED",
                    c1, car6, emp3, giza, giza);
            em.persist(r7);
            em.persist(new Payment(r7, r7.getTotal_cost(), LocalDate.of(2026, 11, 10), "CREDIT_CARD", "REFUNDED"));

            em.getTransaction().commit();
            System.out.println("Seed finished: sample data inserted.");

        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.out.println("Seed failed: " + e.getMessage());
            e.printStackTrace();
        } finally {
            em.close();
        }
    }

    // total_cost = number of days * car daily rate
    private static Reservation reservation(String pickup, String ret, String status,
                                           Customer customer, Car car, Employee employee,
                                           Branch pickupBranch, Branch returnBranch) {
        LocalDate pickupDate = LocalDate.parse(pickup);
        LocalDate returnDate = LocalDate.parse(ret);
        long days = ChronoUnit.DAYS.between(pickupDate, returnDate);
        double total = days * car.getDaily_rate();
        return new Reservation(pickupDate, returnDate, total, status,
                customer, car, employee, pickupBranch, returnBranch);
    }
}
