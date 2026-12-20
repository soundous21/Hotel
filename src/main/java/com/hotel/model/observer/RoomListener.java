package com.hotel.model.observer;

/** Observer pattern: the listener interface. Anything that wants to know when a room becomes free implements it. */
public interface RoomListener {

    void update(String roomNumber);
}
