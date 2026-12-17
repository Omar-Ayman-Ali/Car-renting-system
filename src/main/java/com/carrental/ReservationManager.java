package com.carrental;

import com.carrental.entity.Car;
import com.carrental.entity.Payment;
import com.carrental.entity.Reservation;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.time.LocalDate;

public class ReservationManager {

    private final EntityManagerFactory emf;

    public ReservationManager(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public boolean updateCarDailyRate(int carId, double newRate) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Car car = em.find(Car.class, carId);
            if (car == null) {
                em.getTransaction().rollback();
                return false;
            }
            car.setDaily_rate(newRate);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.out.println("Update failed: " + e.getMessage());
            return false;
        } finally {
            em.close();
        }
    }

    public boolean updateCarMileage(int carId, int newMileage) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Car car = em.find(Car.class, carId);
            if (car == null) {
                em.getTransaction().rollback();
                return false;
            }
            car.setMileage(newMileage);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.out.println("Update failed: " + e.getMessage());
            return false;
        } finally {
            em.close();
        }
    }

    public boolean updateReservationStatus(int reservationId, String newStatus) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Reservation reservation = em.find(Reservation.class, reservationId);
            if (reservation == null) {
                em.getTransaction().rollback();
                return false;
            }
            reservation.setBooking_status(newStatus);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.out.println("Update failed: " + e.getMessage());
            return false;
        } finally {
            em.close();
        }
    }

    public boolean deletePayment(int paymentId) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Payment payment = em.find(Payment.class, paymentId);
            if (payment == null) {
                em.getTransaction().rollback();
                return false;
            }
            em.remove(payment);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.out.println("Delete failed: " + e.getMessage());
            return false;
        } finally {
            em.close();
        }
    }

    public boolean deleteReservation(int reservationId) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Reservation reservation = em.find(Reservation.class, reservationId);
            if (reservation == null) {
                em.getTransaction().rollback();
                return false;
            }
            for (Payment payment : reservation.getPayments()) {
                em.remove(payment);
            }
            em.remove(reservation);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.out.println("Delete failed: " + e.getMessage());
            return false;
        } finally {
            em.close();
        }
    }

    public static void main(String[] args) {
        EntityManagerFactory emf = Persistence.createEntityManagerFactory("carRentalPU");
        try {
            ReservationManager manager = new ReservationManager(emf);

            System.out.println("updateCarDailyRate(6, 650) -> " + manager.updateCarDailyRate(6, 650));
            System.out.println("updateCarDailyRate(6, 600) -> " + manager.updateCarDailyRate(6, 600));
            System.out.println("updateCarMileage(6, 1500) -> " + manager.updateCarMileage(6, 1500));
            System.out.println("updateCarMileage(6, 0) -> " + manager.updateCarMileage(6, 0));

            EntityManager em = emf.createEntityManager();
            int tempPaymentId;
            try {
                em.getTransaction().begin();
                Reservation res = em.find(Reservation.class, 6);
                Payment temp = new Payment(res, 100, LocalDate.now(), "CASH", "PENDING");
                em.persist(temp);
                em.getTransaction().commit();
                tempPaymentId = temp.getPayment_id();
            } finally {
                em.close();
            }

            System.out.println("deletePayment(" + tempPaymentId + ") -> " + manager.deletePayment(tempPaymentId));
            System.out.println("deletePayment(" + tempPaymentId + ") again -> " + manager.deletePayment(tempPaymentId));
        } finally {
            emf.close();
        }
    }
}
