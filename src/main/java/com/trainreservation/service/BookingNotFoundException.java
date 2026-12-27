package com.trainreservation.service;

public class BookingNotFoundException extends RuntimeException {

    public BookingNotFoundException() {
        super("No booking found");
    }
}
