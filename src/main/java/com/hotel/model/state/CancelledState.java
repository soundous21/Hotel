package com.hotel.model.state;

import com.hotel.model.Reservation.Status;

public class CancelledState implements ReservationState {

    @Override public Status status() { return Status.CANCELLED; }

    @Override public boolean canMoveTo(Status next) { return false; }

    @Override public boolean isCancellableByGuest() { return false; }
    @Override public boolean isOrderable() { return false; }
    @Override public boolean blocksRoom() { return false; }
}
