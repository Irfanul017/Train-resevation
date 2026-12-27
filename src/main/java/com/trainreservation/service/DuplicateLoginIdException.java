package com.trainreservation.service;

public class DuplicateLoginIdException extends RuntimeException {

    public DuplicateLoginIdException(String loginId) {
        super("Login ID is already taken: " + loginId);
    }
}
