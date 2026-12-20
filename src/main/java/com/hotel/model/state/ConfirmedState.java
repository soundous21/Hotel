package com.hotel.model.state;

import com.hotel.model.Reservation.Status;

public class ConfirmedState implements ReservationState {

    @Override public Status status() { return Status.CONFIRMED; }

    @Override public boolean canMoveTo(Status next) {
        return next == Status.CHECKED_IN || next == Status.CANCELLED;
    }

    @Override public boolean isCancellableByGuest() { return true; }
    @Override public boolean isOrderable() { return false; }   // room service starts at check-in
    @Override public boolean blocksRoom() { return true; }
}