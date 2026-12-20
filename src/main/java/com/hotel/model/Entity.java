package com.hotel.model;

/** Parent of everything that is stored as a row in a table: it has an id given by the database. */
public abstract class Entity {

    long id;   // filled when a row is loaded (only the model package can write it)

    public long getId() { return id; }
}
