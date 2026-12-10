package com.brewpos.service;

/** A rule was broken (bad input, not enough points, cash too low...). Mapped to HTTP 400. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
