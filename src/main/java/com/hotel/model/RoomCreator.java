package com.hotel.model;

import com.hotel.AppException;

/**
 * Factory Method pattern: the Creator. It never writes "new" for a concrete Room itself.
 * Each concrete creator overrides createRoom() and decides which Room child class is built.
 */
abstract class RoomCreator {

    /** The factory method: every concrete creator returns its own kind of Room. */
    abstract Room createRoom();

    /** The creator's own operation: it works with the product without knowing its concrete class. */
    Room someOperation() {
        Room product = createRoom();
        return product;
    }

    /** Picks the concrete creator that matches the text stored in the database. */
    static RoomCreator forType(String type) {
        if (type == null || type.isBlank()) {
            throw new AppException(400, "Room type is required.");
        }
        return switch (type.trim().toUpperCase()) {
            case SingleRoom.TYPE -> new SingleRoomCreator();
            case DoubleRoom.TYPE -> new DoubleRoomCreator();
            case FamilyRoom.TYPE -> new FamilyRoomCreator();
            case SuiteRoom.TYPE -> new SuiteRoomCreator();
            default -> throw new AppException(400, "Unknown room type: " + type + ".");
        };
    }
}
