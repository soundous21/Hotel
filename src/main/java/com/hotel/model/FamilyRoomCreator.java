package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a FamilyRoom. */
class FamilyRoomCreator extends RoomCreator {

    @Override
    Room createRoom() {
        return new FamilyRoom();
    }
}
