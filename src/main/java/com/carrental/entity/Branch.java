package com.carrental.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "branch")
public class Branch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer branch_id;

    @Column(nullable = false, unique = true)
    private String branch_name;

    private String street;

    private String city;

    @OneToMany(mappedBy = "branch")
    private List<Employee> employees = new ArrayList<>();

    @OneToMany(mappedBy = "branch")
    private List<Car> cars = new ArrayList<>();

    @OneToMany(mappedBy = "pickup_branch")
    private List<Reservation> pickup_reservations = new ArrayList<>();

    @OneToMany(mappedBy = "return_branch")
    private List<Reservation> return_reservations = new ArrayList<>();

    public Branch() {
    }

    public Branch(String branch_name, String street, String city) {
        this.branch_name = branch_name;
        this.street = street;
        this.city = city;
    }

    public Integer getBranch_id() {
        return branch_id;
    }

    public void setBranch_id(Integer branch_id) {
        this.branch_id = branch_id;
    }

    public String getBranch_name() {
        return branch_name;
    }

    public void setBranch_name(String branch_name) {
        this.branch_name = branch_name;
    }

    public String getStreet() {
        return street;
    }

    public void setStreet(String street) {
        this.street = street;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public List<Employee> getEmployees() {
        return employees;
    }

    public void setEmployees(List<Employee> employees) {
        this.employees = employees;
    }

    public List<Car> getCars() {
        return cars;
    }

    public void setCars(List<Car> cars) {
        this.cars = cars;
    }

    public List<Reservation> getPickup_reservations() {
        return pickup_reservations;
    }

    public void setPickup_reservations(List<Reservation> pickup_reservations) {
        this.pickup_reservations = pickup_reservations;
    }

    public List<Reservation> getReturn_reservations() {
        return return_reservations;
    }

    public void setReturn_reservations(List<Reservation> return_reservations) {
        this.return_reservations = return_reservations;
    }
}
