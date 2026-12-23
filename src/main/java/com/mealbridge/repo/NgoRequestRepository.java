package com.mealbridge.repo;

import com.mealbridge.model.NgoRequest;
import com.mealbridge.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NgoRequestRepository extends JpaRepository<NgoRequest, Long> {
    List<NgoRequest> findByNgoIdOrderByRequestDateDesc(Long ngoId);
    List<NgoRequest> findByDonationDonorIdOrderByRequestDateDesc(Long donorId);
    List<NgoRequest> findByDonationIdAndStatus(Long donationId, RequestStatus status);
    List<NgoRequest> findByStatus(RequestStatus status);
    List<NgoRequest> findAllByOrderByRequestDateDesc();
    List<NgoRequest> findByDonationId(Long donationId);
    void deleteByDonationId(Long donationId);
    long countByStatus(RequestStatus status);
}
