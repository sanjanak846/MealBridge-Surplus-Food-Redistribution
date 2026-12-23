package com.mealbridge.repo;

import com.mealbridge.model.Donation;
import com.mealbridge.model.DonationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface DonationRepository extends JpaRepository<Donation, Long> {
    List<Donation> findByDonorIdOrderByCreatedAtDesc(Long donorId);
    List<Donation> findByStatusAndExpiryTimeAfter(DonationStatus status, LocalDateTime time);
    List<Donation> findByStatusInAndExpiryTimeBefore(Collection<DonationStatus> statuses, LocalDateTime time);
    long countByStatus(DonationStatus status);
}
