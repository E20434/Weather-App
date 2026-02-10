package com.example.weatherapi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * DTO for Weather API response sent to clients.
 * This is the cleaned-up response structure that gets returned to API consumers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WeatherResponse implements Serializable {
    
    private String location;
    private String description;
    private CurrentConditions currentConditions;
    private List<DayForecast> days;
    private String timezone;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CurrentConditions implements Serializable {
        private Double temp;
        private Double feelslike;
        private Double humidity;
        private Double windspeed;
        private String conditions;
        private String icon;
        private Long datetime;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DayForecast implements Serializable {
        private String datetime;
        private Double tempmax;
        private Double tempmin;
        private Double temp;
        private Double humidity;
        private Double windspeed;
        private String conditions;
        private String description;
        private String icon;
    }
}