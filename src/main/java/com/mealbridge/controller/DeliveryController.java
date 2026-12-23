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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Volunteer pickup/delivery steps and the NGO's final confirmation. */
@RestController
@RequestMapping("/api/deliveries")
public class DeliveryController {

    private final DeliveryRepository deliveries;
    private final DonationRepository donations;
    private final VolunteerRepository volunteers;
    private final NgoRequestRepository requests;
    private final AuthHelper auth;
    private final ViewBuilder views;

    public DeliveryController(DeliveryRepository deliveries, DonationRepository donations,
                              VolunteerRepository volunteers, NgoRequestRepository requests,
                              AuthHelper auth, ViewBuilder views) {
        this.deliveries = deliveries;
        this.donations = donations;
        this.volunteers = volunteers;
        this.requests = requests;
        this.auth = auth;
        this.views = views;
    }

    private Volunteer volunteerOf(User u) {
        return volunteers.findByUserId(u.id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Volunteer profile not found."));
    }

    private Delivery ownDelivery(Long id, User user) {
        Delivery d = deliveries.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivery not found."));
        if (!d.volunteer.id.equals(volunteerOf(user).id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This delivery is not assigned to you.");
        }
        return d;
    }

    private static ResponseStatusException conflict(String msg) {
        return new ResponseStatusException(HttpStatus.CONFLICT, msg);
    }

    @GetMapping("/mine")
    public List<Map<String, Object>> mine(HttpSession session) {
        User u = auth.require(session, Role.VOLUNTEER);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Delivery d : deliveries.findByVolunteerIdOrderByIdDesc(volunteerOf(u).id)) {
            Map<String, Object> m = views.delivery(d);
            m.put("donation", views.donation(d.donation));
            NgoRequest r = requests.findByDonationIdAndStatus(d.donation.id, RequestStatus.APPROVED)
                    .stream().findFirst().orElse(null);
            m.put("ngo", r == null ? null : views.userBrief(r.ngo));
            out.add(m);
        }
        return out;
    }

    @PutMapping("/{id}/pickup")
    @Transactional
    public Map<String, Object> pickup(@PathVariable Long id, HttpSession session) {
        User u = auth.require(session, Role.VOLUNTEER);
        Delivery d = ownDelivery(id, u);
        if (d.status != DeliveryStatus.ASSIGNED) throw conflict("Pickup was already recorded.");
        d.status = DeliveryStatus.PICKED_UP;
        d.pickupTime = LocalDateTime.now();
        d.donation.status = DonationStatus.PICKED_UP;
        donations.save(d.donation);
        return views.delivery(deliveries.save(d));
    }

    @PutMapping("/{id}/deliver")
    @Transactional
    public Map<String, Object> deliver(@PathVariable Long id, HttpSession session) {
        User u = auth.require(session, Role.VOLUNTEER);
        Delivery d = ownDelivery(id, u);
        if (d.status != DeliveryStatus.PICKED_UP) throw conflict("Mark the food as picked up first.");
        d.status = DeliveryStatus.DELIVERED;
        d.deliveryTime = LocalDateTime.now();
        d.donation.status = DonationStatus.DELIVERED;
        donations.save(d.donation);
        d.volunteer.availability = true;           // free for the next job
        volunteers.save(d.volunteer);
        return views.delivery(deliveries.save(d));
    }

    /** NGO confirms it received the food: Delivered -> Completed. */
    @PutMapping("/{id}/confirm")
    @Transactional
    public Map<String, Object> confirm(@PathVariable Long id, HttpSession session) {
        User ngo = auth.require(session, Role.NGO);
        Delivery d = deliveries.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivery not found."));
        boolean mine = requests.findByDonationIdAndStatus(d.donation.id, RequestStatus.APPROVED)
                .stream().anyMatch(r -> r.ngo.id.equals(ngo.id));
        if (!mine) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This delivery is not for your NGO.");
        if (d.status != DeliveryStatus.DELIVERED || d.donation.status != DonationStatus.DELIVERED) {
            throw conflict("The volunteer has not marked this as delivered yet.");
        }
        d.donation.status = DonationStatus.COMPLETED;
        donations.save(d.donation);
        Map<String, Object> m = new LinkedHashMap<>(views.delivery(d));
        m.put("donationStatus", DonationStatus.COMPLETED);
        return m;
    }
}
