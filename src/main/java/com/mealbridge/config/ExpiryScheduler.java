package com.mealbridge.config;

import com.mealbridge.model.Donation;
import com.mealbridge.model.DonationStatus;
import com.mealbridge.model.NgoRequest;
import com.mealbridge.model.RequestStatus;
import com.mealbridge.repo.DonationRepository;
import com.mealbridge.repo.NgoRequestRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Feature 4 (Expiry system): every minute, mark unclaimed food past its expiry time as EXPIRED. */
@Component
public class ExpiryScheduler {
    private final DonationRepository donations;
    private final NgoRequestRepository requests;

    public ExpiryScheduler(DonationRepository donations, NgoRequestRepository requests) {
        this.donations = donations;
        this.requests = requests;
    }

    @Scheduled(fixedRate = 60_000, initialDelay = 5_000)
    @Transactional
    public void expireOldDonations() {
        List<Donation> old = donations.findByStatusInAndExpiryTimeBefore(
                List.of(DonationStatus.AVAILABLE, DonationStatus.REQUESTED), LocalDateTime.now());
        for (Donation d : old) {
            d.status = DonationStatus.EXPIRED;
            for (NgoRequest r : requests.findByDonationIdAndStatus(d.id, RequestStatus.PENDING)) {
                r.status = RequestStatus.CANCELLED;
            }
        }
    }
}
