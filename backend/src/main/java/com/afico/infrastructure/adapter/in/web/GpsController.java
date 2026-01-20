package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.GpsLocationDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

import java.time.LocalDateTime;

@Slf4j
@Controller
public class GpsController {

    @MessageMapping("/send-location")
    @SendTo("/topic/live-tracking")
    public GpsLocationDto broadcastLocation(GpsLocationDto location) {
        if (location.getTimestamp() == null) {
            location.setTimestamp(LocalDateTime.now());
        }
        log.info("GPS Update: [Collector: {}] -> Lat: {}, Lng: {}", 
                 location.getCollectorId(), location.getLat(), location.getLng());
        return location;
    }
}
