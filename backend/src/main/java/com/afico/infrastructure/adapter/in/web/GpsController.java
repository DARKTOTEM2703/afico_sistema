package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.GpsLocationDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

import java.time.LocalDateTime;

/**
 * GpsController - Real-time Location Tracking
 * 
 * Manages WebSocket connections for real-time GPS tracking of collectors.
 * Uses STOMP protocol for WebSocket messaging.
 * 
 * WebSocket Endpoint: ws://localhost:8888/afico-core/ws-gps
 * Subscribe to: /topic/live-tracking
 * Send locations to: /app/send-location
 */
@Slf4j
@Controller
@Tag(name = "GPS Tracking", description = "Real-time GPS location tracking for collectors via WebSocket")
public class GpsController {

    @MessageMapping("/send-location")
    @SendTo("/topic/live-tracking")
    @Operation(
        summary = "Broadcast collector location",
        description = "Receives GPS coordinates from a collector and broadcasts to all admin subscribers. " +
                     "Used for real-time tracking of payment collectors in the field."
    )
    public GpsLocationDto broadcastLocation(GpsLocationDto location) {
        if (location.getTimestamp() == null) {
            location.setTimestamp(LocalDateTime.now());
        }
        log.info("GPS Update: [Collector: {}] -> Lat: {}, Lng: {}", 
                 location.getCollectorId(), location.getLat(), location.getLng());
        return location;
    }
}
