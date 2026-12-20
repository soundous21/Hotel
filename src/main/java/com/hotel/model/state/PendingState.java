package com.hotel.model.state;

import com.hotel.model.Reservation.Status;

public class PendingState implements ReservationState {

    @Override public Status status() { return Status.PENDING; }

    @Override public boolean canMoveTo(Status next) {
        return next == Status.CONFIRMED || next == Status.CANCELLED;
    }

    @Override public boolean isCancellableByGuest() { return true; }
    @Override public boolean isOrderable() { return false; }
    @Override public boolean blocksRoom() { return true; }
}