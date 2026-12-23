package com.mealbridge.model;

public enum FoodType {
    COOKED_MEAL, BAKERY, PACKAGED, FRUITS_VEGETABLES, OTHER;

    public static FoodType parse(String s) {
        if (s == null) return null;
        try { return FoodType.valueOf(s.trim().toUpperCase()); }
        catch (IllegalArgumentException e) { return null; }
    }
}
