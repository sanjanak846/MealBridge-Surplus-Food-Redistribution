package com.mealbridge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Table: donations */
@Entity
@Table(name = "donations")
public class Donation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "donor_id")
    public User donor;

    @Column(nullable = false, length = 100)
    public String foodName;

    @Column(nullable = false)
    public int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public FoodType foodType;

    @Column(nullable = false)
    public LocalDateTime expiryTime;

    @Column(nullable = false)
    public String address;

    public Double latitude;
    public Double longitude;

    /** Public URL of the uploaded photo, e.g. /uploads/abc.jpg */
    public String image;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public DonationStatus status = DonationStatus.AVAILABLE;

    /** AI feature #3 result stored when posted (donor-side check). */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    public RiskLevel riskLevel;

    /** AI feature #1: what the image check said (null if it was not used). */
    public String aiNote;

    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();

    public Donation() {}
}
