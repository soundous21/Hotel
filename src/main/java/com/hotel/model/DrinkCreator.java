package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a DrinkItem. */
class DrinkCreator extends MenuItemCreator {

    @Override
    MenuItem createMenuItem() {
        return new DrinkItem();
    }
}
