package com.hotel.model.state;

import com.hotel.model.Reservation.Status;

public class CheckedInState implements ReservationState {

    @Override public Status status() { return Status.CHECKED_IN; }

    @Override public boolean canMoveTo(Status next) {
        return next == Status.CHECKED_OUT;
    }

    @Override public boolean isCancellableByGuest() { return false; }
    @Override public boolean isOrderable() { return true; }
    @Override public boolean blocksRoom() { return true; }
}