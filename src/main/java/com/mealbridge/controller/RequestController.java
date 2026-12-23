package com.mealbridge.controller;

import com.mealbridge.model.*;
import com.mealbridge.repo.DeliveryRepository;
import com.mealbridge.repo.DonationRepository;
import com.mealbridge.repo.NgoRequestRepository;
import com.mealbridge.repo.VolunteerRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pickup requests: NGO requests -> Donor approves/rejects -> (Admin assigns volunteer elsewhere). */
@RestController
@RequestMapping("/api/requests")
public class RequestController {

    public record CreateReq(Long donationId) {}

    private final NgoRequestRepository requests;
    private final DonationRepository donations;
    private final DeliveryRepository deliveries;
    private final VolunteerRepository volunteers;
    private final AuthHelper auth;
    private final ViewBuilder views;

    public RequestController(NgoRequestRepository requests, DonationRepository donations,
                             DeliveryRepository deliveries, VolunteerRepository volunteers,
                             AuthHelper auth, ViewBuilder views) {
        this.requests = requests;
        this.donations = donations;
        this.deliveries = deliveries;
        this.volunteers = volunteers;
        this.auth = auth;
        this.views = views;
    }

    private NgoRequest find(Long id) {
        return requests.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
    }

    private static ResponseStatusException conflict(String msg) {
        return new ResponseStatusException(HttpStatus.CONFLICT, msg);
    }

    @PostMapping
    @Transactional
    public Map<String, Object> create(@RequestBody CreateReq req, HttpSession session) {
        User ngo = auth.require(session, Role.NGO);
        if (req == null || req.donationId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a donation first.");
        }
        Donation d = donations.findById(req.donationId()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donation not found."));
        if (d.status != DonationStatus.AVAILABLE || !d.expiryTime.isAfter(LocalDateTime.now())) {
            throw conflict("This donation is no longer available.");
        }
        NgoRequest r = new NgoRequest();
        r.ngo = ngo;
        r.donation = d;
        r.status = RequestStatus.PENDING;
        d.status = DonationStatus.REQUESTED;
        donations.save(d);
        return views.request(requests.save(r));
    }

    @GetMapping("/mine")
    public List<Map<String, Object>> mine(HttpSession session) {
        User ngo = auth.require(session, Role.NGO);
        List<Map<String, Object>> out = new ArrayList<>();
        for (NgoRequest r : requests.findByNgoIdOrderByRequestDateDesc(ngo.id)) out.add(views.request(r));
        return out;
    }

    @GetMapping("/incoming")
    public List<Map<String, Object>> incoming(HttpSession session) {
        User donor = auth.require(session, Role.DONOR);
        List<Map<String, Object>> out = new ArrayList<>();
        for (NgoRequest r : requests.findByDonationDonorIdOrderByRequestDateDesc(donor.id)) out.add(views.request(r));
        return out;
    }

    private NgoRequest pendingOwnedByDonor(Long id, User donor) {
        NgoRequest r = find(id);
        if (!r.donation.donor.id.equals(donor.id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This request is not for your donation.");
        }
        if (r.status != RequestStatus.PENDING) throw conflict("This request has already been handled.");
        return r;
    }

    @PutMapping("/{id}/approve")
    @Transactional
    public Map<String, Object> approve(@PathVariable Long id, HttpSession session) {
        User donor = auth.require(session, Role.DONOR);
        NgoRequest r = pendingOwnedByDonor(id, donor);
        if (!r.donation.expiryTime.isAfter(LocalDateTime.now())) {
            throw conflict("This donation has expired.");
        }
        r.status = RequestStatus.APPROVED;
        r.donation.status = DonationStatus.APPROVED;
        donations.save(r.donation);
        return views.request(requests.save(r));
    }

    @PutMapping("/{id}/reject")
    @Transactional
    public Map<String, Object> reject(@PathVariable Long id, HttpSession session) {
        User donor = auth.require(session, Role.DONOR);
        NgoRequest r = pendingOwnedByDonor(id, donor);
        r.status = RequestStatus.REJECTED;
        relist(r.donation);
        return views.request(requests.save(r));
    }

    /** NGO cancels before the food is picked up. The donation goes back on the list (if still fresh). */
    @PutMapping("/{id}/cancel")
    @Transactional
    public Map<String, Object> cancel(@PathVariable Long id, HttpSession session) {
        User ngo = auth.require(session, Role.NGO);
        NgoRequest r = find(id);
        if (!r.ngo.id.equals(ngo.id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This is not your request.");
        }
        if (r.status != RequestStatus.PENDING && r.status != RequestStatus.APPROVED) {
            throw conflict("This request can no longer be cancelled.");
        }
        Delivery del = deliveries.findByDonationId(r.donation.id).orElse(null);
        if (del != null) {
            if (del.status != DeliveryStatus.ASSIGNED) throw conflict("Cannot cancel after the food has been picked up.");
            del.volunteer.availability = true;
            volunteers.save(del.volunteer);
            deliveries.delete(del);
        }
        r.status = RequestStatus.CANCELLED;
        relist(r.donation);
        return views.request(requests.save(r));
    }

    private void relist(Donation d) {
        d.status = d.expiryTime.isAfter(LocalDateTime.now()) ? DonationStatus.AVAILABLE : DonationStatus.EXPIRED;
        donations.save(d);
    }
}
