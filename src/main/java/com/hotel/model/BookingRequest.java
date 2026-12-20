package com.hotel.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Everything needed to book a room, kept together in one object that can never change after it is created. */
public record BookingRequest(User user, long roomId, LocalDate checkIn, LocalDate checkOut,
                             int guests, String specialRequests) {

    public long nights() {
        return ChronoUnit.DAYS.between(checkIn, checkOut);
    }
}
