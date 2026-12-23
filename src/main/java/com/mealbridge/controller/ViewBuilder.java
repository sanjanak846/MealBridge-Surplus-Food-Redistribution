package com.mealbridge.controller;

import com.mealbridge.model.*;
import com.mealbridge.repo.DeliveryRepository;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Builds the JSON shapes sent to the browser (keeps passwords/emails of other users out). */
@Component
public class ViewBuilder {
    private final DeliveryRepository deliveries;

    public ViewBuilder(DeliveryRepository deliveries) {
        this.deliveries = deliveries;
    }

    public Map<String, Object> userBrief(User u) {
        if (u == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id);
        m.put("name", u.name);
        m.put("phone", u.phone);
        m.put("address", u.address);
        m.put("latitude", u.latitude);
        m.put("longitude", u.longitude);
        return m;
    }

    public Map<String, Object> donation(Donation d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id);
        m.put("foodName", d.foodName);
        m.put("quantity", d.quantity);
        m.put("foodType", d.foodType);
        m.put("expiryTime", d.expiryTime);
        m.put("address", d.address);
        m.put("latitude", d.latitude);
        m.put("longitude", d.longitude);
        m.put("image", d.image);
        m.put("status", d.status);
        m.put("riskLevel", d.riskLevel);
        m.put("aiNote", d.aiNote);
        m.put("createdAt", d.createdAt);
        m.put("donor", userBrief(d.donor));
        return m;
    }

    public Map<String, Object> delivery(Delivery d) {
        if (d == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id);
        m.put("status", d.status);
        m.put("pickupTime", d.pickupTime);
        m.put("deliveryTime", d.deliveryTime);
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", d.volunteer.id);
        v.put("name", d.volunteer.user.name);
        v.put("phone", d.volunteer.user.phone);
        m.put("volunteer", v);
        return m;
    }

    public Map<String, Object> request(NgoRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id);
        m.put("status", r.status);
        m.put("requestDate", r.requestDate);
        m.put("donation", donation(r.donation));
        m.put("ngo", userBrief(r.ngo));
        m.put("delivery", delivery(deliveries.findByDonationId(r.donation.id).orElse(null)));
        return m;
    }
}
