package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a DessertItem. */
class DessertCreator extends MenuItemCreator {

    @Override
    MenuItem createMenuItem() {
        return new DessertItem();
    }
}
