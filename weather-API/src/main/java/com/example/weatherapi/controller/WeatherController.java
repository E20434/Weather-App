package com.example.weatherapi.controller;

import com.example.weatherapi.dto.WeatherResponse;
import com.example.weatherapi.service.WeatherService;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/weather")
@RequiredArgsConstructor
@Validated
@Slf4j
public class WeatherController {
    
    private final WeatherService weatherService;
    
    @GetMapping("/{location}")
    public ResponseEntity<WeatherResponse> getWeather(
            @PathVariable @NotBlank(message = "Location cannot be empty") String location) {
        
        log.info("Received weather request for location: {}", location);
        WeatherResponse weather = weatherService.getWeather(location);
        return ResponseEntity.ok(weather);
    }
    
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Weather API is running");
    }
}