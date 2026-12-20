package com.hotel.model.state;

import com.hotel.model.Reservation.Status;

public interface ReservationState {

    Status status();

    boolean canMoveTo(Status next);

    boolean isCancellableByGuest();

    boolean isOrderable();

    boolean blocksRoom();
}