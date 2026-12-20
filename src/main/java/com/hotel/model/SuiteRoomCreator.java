package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a SuiteRoom. */
class SuiteRoomCreator extends RoomCreator {

    @Override
    Room createRoom() {
        return new SuiteRoom();
    }
}
