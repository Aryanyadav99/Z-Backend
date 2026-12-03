package com.z.exception;

/**
 * Also used when a record exists but belongs to another user, so ownership is never leaked.
 */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String what) {
        super(what + " not found");
    }
}
