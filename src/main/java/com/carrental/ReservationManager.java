package com.carrental;

import com.carrental.entity.Car;
import com.carrental.entity.Customer;
import com.carrental.entity.Payment;
import com.carrental.entity.Reservation;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.function.Function;

public class ReservationManager {

    private final EntityManagerFactory emf;

    public ReservationManager(EntityManagerFactory emf) {
        this.emf = emf;
    }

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
