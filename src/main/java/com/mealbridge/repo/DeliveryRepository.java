package com.mealbridge.repo;

import com.mealbridge.model.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {
    List<Delivery> findByVolunteerIdOrderByIdDesc(Long volunteerId);
    Optional<Delivery> findByDonationId(Long donationId);
}
