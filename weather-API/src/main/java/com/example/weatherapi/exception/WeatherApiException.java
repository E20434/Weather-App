package com.example.weatherapi.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class WeatherApiException extends RuntimeException {
    
    private final HttpStatus status;
    
    public WeatherApiException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }
}