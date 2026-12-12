package com.netflow;

/** Unchecked wrapper for SQLException so the rest of the program does not need try/catch around every query. */
final class DbException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    DbException(String message, Throwable cause) { super(message, cause); }
}
