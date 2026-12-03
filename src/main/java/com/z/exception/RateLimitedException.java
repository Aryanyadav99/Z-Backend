package com.z.exception;

public class RateLimitedException extends RuntimeException {
    public RateLimitedException() {
        super("Too many AI requests. Wait a minute.");
    }
}
