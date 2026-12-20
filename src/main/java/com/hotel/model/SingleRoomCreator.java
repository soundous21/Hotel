package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a SingleRoom. */
class SingleRoomCreator extends RoomCreator {

    @Override
    Room createRoom() {
        return new SingleRoom();
    }
}
