package com.hotel.model.observer;

import com.hotel.model.Notification;

/** Observer pattern: a concrete listener. It saves a notification for one guest (the bell in the menu bar). */
public class GuestNotifier implements RoomListener {

    private final long userId;

    public GuestNotifier(long userId) {
        this.userId = userId;
    }

    @Override
    public void update(String roomNumber) {
        Notification.create(userId, "Room " + roomNumber + " is free now. You can book it.");
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof GuestNotifier other && other.userId == userId;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(userId);
    }
}
