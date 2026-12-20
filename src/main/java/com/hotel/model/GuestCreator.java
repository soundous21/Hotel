package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a Guest. */
class GuestCreator extends UserCreator {

    @Override
    User createUser() {
        return new Guest();
    }
}
