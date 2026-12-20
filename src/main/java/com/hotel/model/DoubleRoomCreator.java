package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a DoubleRoom. */
class DoubleRoomCreator extends RoomCreator {

    @Override
    Room createRoom() {
        return new DoubleRoom();
    }
}
