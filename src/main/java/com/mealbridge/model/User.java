package com.mealbridge.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

/** Table: users  (Donor / NGO / Volunteer / Admin are roles of one user table). */
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 100)
    public String name;

    @Column(nullable = false, unique = true, length = 100)
    public String email;

    @JsonIgnore                      // never send the password hash to the browser
    @Column(nullable = false)
    public String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public Role role;

    @Column(length = 15)
    public String phone;

    public String address;
    public Double latitude;
    public Double longitude;

    @Column(nullable = false)
    public boolean active = true;

    public User() {}
}
