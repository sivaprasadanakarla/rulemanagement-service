package com.fraud.rulemanagement.exception;

public class DrlConversionException extends RuntimeException {
    public DrlConversionException(String message) {
        super(message);
    }

    public DrlConversionException(String message, Throwable cause) {
        super(message, cause);
    }
}
