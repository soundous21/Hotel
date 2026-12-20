package com.hotel.model;

/**
 * Factory Method pattern: the Creator. It never writes "new" for a concrete User itself.
 * Each concrete creator overrides createUser() and decides which User child class is built.
 */
abstract class UserCreator {

    /** The factory method: every concrete creator returns its own kind of User. */
    abstract User createUser();

    /** The creator's own operation: it works with the product without knowing its concrete class. */
    User someOperation() {
        User product = createUser();
        return product;
    }

    /** Picks the concrete creator that matches the text stored in the database. */
    static UserCreator forRole(String role) {
        return switch (role) {
            case Guest.ROLE -> new GuestCreator();
            case Admin.ROLE -> new AdminCreator();
            default -> throw new IllegalStateException("Unknown role in the database: " + role);
        };
    }
}
