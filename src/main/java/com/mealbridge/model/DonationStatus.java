package com.mealbridge.model;

/** Matches the state diagram: Available -> Requested -> Approved -> Picked Up -> Delivered -> Completed (+ Expired). */
public enum DonationStatus { AVAILABLE, REQUESTED, APPROVED, PICKED_UP, DELIVERED, COMPLETED, EXPIRED }
