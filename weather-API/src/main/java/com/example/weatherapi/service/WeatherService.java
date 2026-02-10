package com.example.weatherapi.service;

import com.example.weatherapi.dto.VisualCrossingResponse;
import com.example.weatherapi.dto.WeatherResponse;
import com.example.weatherapi.exception.WeatherApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class WeatherService {
    
    private final WebClient webClient;
    
    @Value("${weather.api.key}")
    private String apiKey;
    
    @Cacheable(value = "weather", key = "#location.toLowerCase()")
    public WeatherResponse getWeather(String location) {
        log.info("Fetching weather data for location: {}", location);
        
        try {
            VisualCrossingResponse response = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/{location}")
                            .queryParam("key", apiKey)
                            .queryParam("unitGroup", "metric")
                            .queryParam("include", "current,days")
                            .queryParam("contentType", "json")
                            .build(location))
                    .retrieve()
                    .bodyToMono(VisualCrossingResponse.class)
                    .block();
            
            if (response == null) {
                throw new WeatherApiException("No weather data received", HttpStatus.NOT_FOUND);
            }
            
            return mapToWeatherResponse(response);
            
        } catch (WebClientResponseException.BadRequest e) {
            log.error("Invalid location: {}", location, e);
            throw new WeatherApiException("Invalid location provided", HttpStatus.BAD_REQUEST);
        } catch (WebClientResponseException.Unauthorized e) {
            log.error("Unauthorized API request", e);
            throw new WeatherApiException("Weather API authentication failed", HttpStatus.UNAUTHORIZED);
        } catch (WebClientResponseException e) {
            log.error("Weather API error: {}", e.getMessage(), e);
            throw new WeatherApiException("Weather service unavailable", HttpStatus.SERVICE_UNAVAILABLE);
        } catch (Exception e) {
            log.error("Unexpected error fetching weather data", e);
            throw new WeatherApiException("Failed to fetch weather data", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
    
    private WeatherResponse mapToWeatherResponse(VisualCrossingResponse vcResponse) {
        WeatherResponse.CurrentConditions currentConditions = null;
        
        if (vcResponse.getCurrentConditions() != null) {
            VisualCrossingResponse.CurrentConditions vc = vcResponse.getCurrentConditions();
            currentConditions = WeatherResponse.CurrentConditions.builder()
                    .temp(vc.getTemp())
                    .feelslike(vc.getFeelslike())
                    .humidity(vc.getHumidity())
                    .windspeed(vc.getWindspeed())
                    .conditions(vc.getConditions())
                    .icon(vc.getIcon())
                    .datetime(vc.getDatetimeEpoch())
                    .build();
        }
        
        return WeatherResponse.builder()
                .location(vcResponse.getResolvedAddress())
                .description(vcResponse.getDescription())
                .timezone(vcResponse.getTimezone())
                .currentConditions(currentConditions)
                .days(vcResponse.getDays() != null ? 
                        vcResponse.getDays().stream()
                                .map(this::mapDay)
                                .collect(Collectors.toList()) : null)
                .build();
    }
    
    private WeatherResponse.DayForecast mapDay(VisualCrossingResponse.Day day) {
        return WeatherResponse.DayForecast.builder()
                .datetime(day.getDatetime())
                .tempmax(day.getTempmax())
                .tempmin(day.getTempmin())
                .temp(day.getTemp())
                .humidity(day.getHumidity())
                .windspeed(day.getWindspeed())
                .conditions(day.getConditions())
                .description(day.getDescription())
                .icon(day.getIcon())
                .build();
    }
}