package com.mealbridge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Table: ngo_requests */
@Entity
@Table(name = "ngo_requests")
public class NgoRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ngo_id")
    public User ngo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "donation_id")
    public Donation donation;

    @Column(nullable = false)
    public LocalDateTime requestDate = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public RequestStatus status = RequestStatus.PENDING;

    public NgoRequest() {}
}
