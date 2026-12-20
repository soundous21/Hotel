package com.hotel.model;

/** A main course. */
public class MainDish extends MenuItem {

    public static final String CATEGORY = "MAIN";

    MainDish() {
    }

    @Override public String getCategory() { return CATEGORY; }
}
