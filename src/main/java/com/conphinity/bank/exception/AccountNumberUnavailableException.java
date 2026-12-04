package com.conphinity.bank.exception;

/** Thrown when retries for a unique account number are exhausted. Maps to 503, so the client may retry. */
public class AccountNumberUnavailableException extends RuntimeException {

    public AccountNumberUnavailableException(String message) {
        super(message);
    }
}
