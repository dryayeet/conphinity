package com.conphinity.bank.exception;

/** Thrown when a login is attempted during a lockout window. Maps to 423 Locked. */
public class LockedAccountException extends RuntimeException {

    public LockedAccountException(String message) {
        super(message);
    }
}
