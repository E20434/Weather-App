package com.example.weatherapi.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for mapping Visual Crossing Weather API response.
 * This class maps the JSON response from the external API.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class VisualCrossingResponse {
    
    private String resolvedAddress;
    private String description;
    private String timezone;
    private CurrentConditions currentConditions;
    private List<Day> days;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CurrentConditions {
        private Long datetimeEpoch;
        private Double temp;
        private Double feelslike;
        private Double humidity;
        private Double windspeed;
        private String conditions;
        private String icon;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Day {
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