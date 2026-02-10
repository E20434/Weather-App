package com.example.weatherapi.exception;

/**
 * Exception thrown when a client exceeds the rate limit.
 * This exception is caught by the GlobalExceptionHandler 
 * and returned as a 429 Too Many Requests response.
 */
public class RateLimitExceededException extends RuntimeException {
    
    public RateLimitExceededException(String message) {
        super(message);
    }
    
    public RateLimitExceededException(String message, Throwable cause) {
        super(message, cause);
    }
}