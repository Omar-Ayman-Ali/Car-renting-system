package com.carrental.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reservation")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer reservation_id;

    @Column(nullable = false)
    private LocalDate pickup_date;

    @Column(nullable = false)
    private LocalDate return_date;

    @Column(nullable = false)
    private double total_cost;

    @Column(nullable = false)
    private String booking_status;

    @ManyToOne
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne
    @JoinColumn(name = "car_id", nullable = false)
    private Car car;

    @ManyToOne
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne
    @JoinColumn(name = "pickup_branch_id", nullable = false)
    private Branch pickup_branch;

    @ManyToOne
    @JoinColumn(name = "return_branch_id", nullable = false)
    private Branch return_branch;

    @OneToMany(mappedBy = "reservation")
    private List<Payment> payments = new ArrayList<>();

    public Reservation() {
    }

    public Reservation(LocalDate pickup_date, LocalDate return_date,
                       double total_cost, String booking_status,
                       Customer customer, Car car, Employee employee,
                       Branch pickup_branch, Branch return_branch) {
        this.pickup_date = pickup_date;
        this.return_date = return_date;
        this.total_cost = total_cost;
        this.booking_status = booking_status;
        this.customer = customer;
        this.car = car;
        this.employee = employee;
        this.pickup_branch = pickup_branch;
        this.return_branch = return_branch;
    }

    public Integer getReservation_id() {
        return reservation_id;
    }

    public void setReservation_id(Integer reservation_id) {
        this.reservation_id = reservation_id;
    }

    public LocalDate getPickup_date() {
        return pickup_date;
    }

    public void setPickup_date(LocalDate pickup_date) {
        this.pickup_date = pickup_date;
    }

    public LocalDate getReturn_date() {
        return return_date;
    }

    public void setReturn_date(LocalDate return_date) {
        this.return_date = return_date;
    }

    public double getTotal_cost() {
        return total_cost;
    }

    public void setTotal_cost(double total_cost) {
        this.total_cost = total_cost;
    }

    public String getBooking_status() {
        return booking_status;
    }

    public void setBooking_status(String booking_status) {
        this.booking_status = booking_status;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public Car getCar() {
        return car;
    }

    public void setCar(Car car) {
        this.car = car;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    public Branch getPickup_branch() {
        return pickup_branch;
    }

    public void setPickup_branch(Branch pickup_branch) {
        this.pickup_branch = pickup_branch;
    }

    public Branch getReturn_branch() {
        return return_branch;
    }

    public void setReturn_branch(Branch return_branch) {
        this.return_branch = return_branch;
    }

    public List<Payment> getPayments() {
        return payments;
    }

    public void setPayments(List<Payment> payments) {
        this.payments = payments;
    }
}
