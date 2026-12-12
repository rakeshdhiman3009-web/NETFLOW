package com.netflow;

/** CHECKED exception (extends Exception): callers must catch it or declare "throws". Wraps the original cause. */
final class ImportException extends Exception {
    private static final long serialVersionUID = 1L;

    ImportException(String message) { super(message); }

    ImportException(String message, Throwable cause) { super(message, cause); }
}
