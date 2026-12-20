package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds an Admin. */
class AdminCreator extends UserCreator {

    @Override
    User createUser() {
        return new Admin();
    }
}
