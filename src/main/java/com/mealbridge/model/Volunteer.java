package com.mealbridge.model;

import jakarta.persistence.*;

/** Table: volunteers (1:1 with a users row whose role is VOLUNTEER). */
@Entity
@Table(name = "volunteers")
public class Volunteer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", unique = true)
    public User user;

    @Column(nullable = false)
    public boolean availability = true;

    public Volunteer() {}
}
