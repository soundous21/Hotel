package com.hotel.model;

/** A hotel employee: can use the admin pages. */
public class Admin extends User {

    public static final String ROLE = "ADMIN";

    Admin() {
    }

    @Override public String getRole() { return ROLE; }

    @Override public boolean isAdmin() { return true; }

    /** Creates an admin account. */
    public static Admin register(String fullName, String email, String phone, String password) {
        return (Admin) insert(ROLE, fullName, email, phone, password);
    }
}
