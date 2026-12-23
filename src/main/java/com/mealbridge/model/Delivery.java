package com.mealbridge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Table: deliveries (one per donation). */
@Entity
@Table(name = "deliveries")
public class Delivery {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "volunteer_id")
    public Volunteer volunteer;

    @OneToOne(optional = false)
    @JoinColumn(name = "donation_id", unique = true)
    public Donation donation;

    public LocalDateTime pickupTime;
    public LocalDateTime deliveryTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public DeliveryStatus status = DeliveryStatus.ASSIGNED;

    public Delivery() {}
}
