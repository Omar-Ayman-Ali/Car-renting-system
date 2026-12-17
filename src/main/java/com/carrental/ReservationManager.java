package com.carrental;

import com.carrental.entity.Car;
import com.carrental.entity.Customer;
import com.carrental.entity.Payment;
import com.carrental.entity.Reservation;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.function.Function;

/**
 * Bonus Task 2: update and delete existing records using EntityManager.
 *
 * Updates load the entity with em.find(), change it with a setter, and let
 * Hibernate write the change on commit (dirty checking).
 * Deletes load the entity and call em.remove().
 *
 * Every method returns false when the record does not exist.
 */
public class ReservationManager {

    private final EntityManagerFactory emf;

    public ReservationManager(EntityManagerFactory emf) {
        this.emf = emf;
    }

    // ---------------------------------------------------------------- updates

    public boolean updateCarDailyRate(int carId, double newRate) {
        if (newRate <= 0) {
            throw new IllegalArgumentException("Daily rate must be positive");
        }
        return inTransaction(em -> {
            Car car = em.find(Car.class, carId);
            if (car == null) {
                return false;
            }
            car.setDaily_rate(newRate);
            return true;
        });
    }

    public boolean updateCarStatus(int carId, String newStatus) {
        return inTransaction(em -> {
            Car car = em.find(Car.class, carId);
            if (car == null) {
                return false;
            }
            car.setStatus(newStatus);
            return true;
        });
    }

    public boolean updateCarMileage(int carId, int newMileage) {
        return inTransaction(em -> {
            Car car = em.find(Car.class, carId);
            if (car == null) {
                return false;
            }
            car.setMileage(newMileage);
            return true;
        });
    }

    public boolean updateCustomerContact(int customerId, String newEmail, String newPhone) {
        return inTransaction(em -> {
            Customer customer = em.find(Customer.class, customerId);
            if (customer == null) {
                return false;
            }
            customer.setEmail(newEmail);
            customer.setPhone(newPhone);
            return true;
        });
    }

    public boolean updateReservationStatus(int reservationId, String newStatus) {
        return inTransaction(em -> {
            Reservation reservation = em.find(Reservation.class, reservationId);
            if (reservation == null) {
                return false;
            }
            reservation.setBooking_status(newStatus);
            return true;
        });
    }

    public boolean updatePaymentStatus(int paymentId, String newStatus) {
        return inTransaction(em -> {
            Payment payment = em.find(Payment.class, paymentId);
            if (payment == null) {
                return false;
            }
            payment.setPayment_status(newStatus);
            return true;
        });
    }

    // ---------------------------------------------------------------- deletes

    public boolean deletePayment(int paymentId) {
        return inTransaction(em -> {
            Payment payment = em.find(Payment.class, paymentId);
            if (payment == null) {
                return false;
            }
            em.remove(payment);
            return true;
        });
    }

    /** Deletes a reservation together with its payments (payment.reservation_id is NOT NULL). */
    public boolean deleteReservation(int reservationId) {
        return inTransaction(em -> {
            Reservation reservation = em.find(Reservation.class, reservationId);
            if (reservation == null) {
                return false;
            }
            for (Payment payment : reservation.getPayments()) {
                em.remove(payment);
            }
            em.remove(reservation);
            return true;
        });
    }

    /** Deletes a customer only if they have no reservations, so booking history is never lost. */
    public boolean deleteCustomer(int customerId) {
        return inTransaction(em -> {
            Customer customer = em.find(Customer.class, customerId);
            if (customer == null) {
                return false;
            }
            if (!customer.getReservations().isEmpty()) {
                throw new IllegalStateException("Customer " + customerId + " has reservations and cannot be deleted");
            }
            em.remove(customer);
            return true;
        });
    }

    // ---------------------------------------------------------------- helper

    /** Runs the work in one transaction; rolls back and rethrows on any error. */
    private <T> T inTransaction(Function<EntityManager, T> work) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            T result = work.apply(em);
            em.getTransaction().commit();
            return result;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }
}
