package com.hotel.model;

/** A customer: can book rooms and order room service, but cannot use the admin pages. */
public class Guest extends User {

    public static final String ROLE = "GUEST";

    Guest() {
    }

    @Override public String getRole() { return ROLE; }

    @Override public boolean isAdmin() { return false; }

    /** Creates a guest account. */
    public static Guest register(String fullName, String email, String phone, String password) {
        return (Guest) insert(ROLE, fullName, email, phone, password);
    }
}
