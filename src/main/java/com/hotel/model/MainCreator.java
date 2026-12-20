package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a MainDish. */
class MainCreator extends MenuItemCreator {

    @Override
    MenuItem createMenuItem() {
        return new MainDish();
    }
}
