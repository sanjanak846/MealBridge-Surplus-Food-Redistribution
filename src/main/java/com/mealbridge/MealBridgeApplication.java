package com.mealbridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class MealBridgeApplication {
    public static void main(String[] args) {
        // Expiry times are stored without a timezone, so the server must use the same clock as its users.
        // Default: India. Change with  -Dmealbridge.tz=Europe/London  if you deploy elsewhere.
        TimeZone.setDefault(TimeZone.getTimeZone(System.getProperty("mealbridge.tz", "Asia/Kolkata")));
        SpringApplication.run(MealBridgeApplication.class, args);
    }
}
