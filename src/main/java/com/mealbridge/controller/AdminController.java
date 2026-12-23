package com.mealbridge.controller;

import com.mealbridge.model.*;
import com.mealbridge.repo.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public record AssignReq(Long requestId, Long volunteerId) {}
    public record ActiveReq(Boolean active) {}

    private final UserRepository users;
    private final DonationRepository donations;
    private final NgoRequestRepository requests;
    private final VolunteerRepository volunteers;
    private final DeliveryRepository deliveries;
    private final AuthHelper auth;
    private final ViewBuilder views;

    public AdminController(UserRepository users, DonationRepository donations, NgoRequestRepository requests,
                           VolunteerRepository volunteers, DeliveryRepository deliveries,
                           AuthHelper auth, ViewBuilder views) {
        this.users = users;
        this.donations = donations;
        this.requests = requests;
        this.volunteers = volunteers;
        this.deliveries = deliveries;
        this.auth = auth;
        this.views = views;
    }

    /** Approved requests that still need a volunteer. */
    @GetMapping("/assignments/pending")
    public List<Map<String, Object>> pendingAssignments(HttpSession session) {
        auth.require(session, Role.ADMIN);
        List<Map<String, Object>> out = new ArrayList<>();
        for (NgoRequest r : requests.findByStatus(RequestStatus.APPROVED)) {
            if (deliveries.findByDonationId(r.donation.id).isEmpty()) out.add(views.request(r));
        }
        return out;
    }

    @GetMapping("/volunteers")
    public List<Map<String, Object>> volunteerList(HttpSession session) {
        auth.require(session, Role.ADMIN);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Volunteer v : volunteers.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", v.id);
            m.put("name", v.user.name);
            m.put("phone", v.user.phone);
            m.put("address", v.user.address);
            m.put("availability", v.availability);
            out.add(m);
        }
        return out;
    }

    @PostMapping("/assign")
    @Transactional
    public Map<String, Object> assign(@RequestBody AssignReq req, HttpSession session) {
        auth.require(session, Role.ADMIN);
        if (req == null || req.requestId() == null || req.volunteerId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a request and a volunteer.");
        }
        NgoRequest r = requests.findById(req.requestId()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found."));
        Volunteer v = volunteers.findById(req.volunteerId()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Volunteer not found."));
        if (r.status != RequestStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only approved requests can be assigned.");
        }
        if (deliveries.findByDonationId(r.donation.id).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A volunteer is already assigned.");
        }
        if (!v.availability || !v.user.active) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This volunteer is not available.");
        }
        if (!r.donation.expiryTime.isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This donation has expired.");
        }
        Delivery d = new Delivery();
        d.volunteer = v;
        d.donation = r.donation;
        d.status = DeliveryStatus.ASSIGNED;
        v.availability = false;
        volunteers.save(v);
        return views.delivery(deliveries.save(d));
    }

    @GetMapping("/users")
    public List<User> allUsers(HttpSession session) {
        auth.require(session, Role.ADMIN);
        return users.findAll();
    }

    @PutMapping("/users/{id}/active")
    public User setActive(@PathVariable Long id, @RequestBody ActiveReq req, HttpSession session) {
        User admin = auth.require(session, Role.ADMIN);
        User u = users.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (u.role == Role.ADMIN || u.id.equals(admin.id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin accounts cannot be disabled.");
        }
        if (req == null || req.active() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing 'active' value.");
        }
        u.active = req.active();
        return users.save(u);
    }

    @GetMapping("/donations")
    public List<Map<String, Object>> allDonations(HttpSession session) {
        auth.require(session, Role.ADMIN);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Donation d : donations.findAll()) out.add(views.donation(d));
        out.sort((a, b) -> ((Long) b.get("id")).compareTo((Long) a.get("id")));
        return out;
    }

    @GetMapping("/requests")
    public List<Map<String, Object>> allRequests(HttpSession session) {
        auth.require(session, Role.ADMIN);
        List<Map<String, Object>> out = new ArrayList<>();
        for (NgoRequest r : requests.findAllByOrderByRequestDateDesc()) out.add(views.request(r));
        return out;
    }
}
