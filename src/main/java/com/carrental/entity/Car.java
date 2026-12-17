package com.carrental.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "car")
public class Car {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer car_id;

    @Column(nullable = false, unique = true)
    private String license_plate;

    @Column(nullable = false)
    private String car_model;

    @Column(nullable = false)
    private String manufacturer;

    private LocalDate manufacture_date;

    @Column(nullable = false)
    private double daily_rate;

    @Column(nullable = false)
    private String status = "AVAILABLE";

    @Column(nullable = false)
    private String category_name;

    @Column(nullable = false)
    private int seating_capacity;

    // added by migration V3__add_car_mileage.sql
    @Column(nullable = false)
    private int mileage = 0;

    @ManyToOne
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @OneToMany(mappedBy = "car")
    private List<Reservation> reservations = new ArrayList<>();

    public Car() {
    }

    public Car(String license_plate, String car_model, String manufacturer,
               LocalDate manufacture_date, double daily_rate, String status,
               String category_name, int seating_capacity, Branch branch) {
        this.license_plate = license_plate;
        this.car_model = car_model;
        this.manufacturer = manufacturer;
        this.manufacture_date = manufacture_date;
        this.daily_rate = daily_rate;
        if (status != null) {
            this.status = status;
        }
        this.category_name = category_name;
        this.seating_capacity = seating_capacity;
        this.branch = branch;
    }

    public Integer getCar_id() {
        return car_id;
    }

    public void setCar_id(Integer car_id) {
        this.car_id = car_id;
    }

    public String getLicense_plate() {
        return license_plate;
    }

    public void setLicense_plate(String license_plate) {
        this.license_plate = license_plate;
    }

    public String getCar_model() {
        return car_model;
    }

    public void setCar_model(String car_model) {
        this.car_model = car_model;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public void setManufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
    }

    public LocalDate getManufacture_date() {
        return manufacture_date;
    }

    public void setManufacture_date(LocalDate manufacture_date) {
        this.manufacture_date = manufacture_date;
    }

    public double getDaily_rate() {
        return daily_rate;
    }

    public void setDaily_rate(double daily_rate) {
        this.daily_rate = daily_rate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCategory_name() {
        return category_name;
    }

    public void setCategory_name(String category_name) {
        this.category_name = category_name;
    }

    public int getSeating_capacity() {
        return seating_capacity;
    }

    public void setSeating_capacity(int seating_capacity) {
        this.seating_capacity = seating_capacity;
    }

    public int getMileage() {
        return mileage;
    }

    public void setMileage(int mileage) {
        this.mileage = mileage;
    }

    public Branch getBranch() {
        return branch;
    }

    public void setBranch(Branch branch) {
        this.branch = branch;
    }

    public List<Reservation> getReservations() {
        return reservations;
    }

    public void setReservations(List<Reservation> reservations) {
        this.reservations = reservations;
    }
}
