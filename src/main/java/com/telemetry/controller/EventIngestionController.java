package com.telemetry.controller;

import com.telemetry.dto.ApiResponse;
import com.telemetry.event.TelemetryEventRequest;
import com.telemetry.service.EventIngestionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/telemetry/events")
@RequiredArgsConstructor
@Slf4j
public class EventIngestionController {
    private final EventIngestionService eventIngestionService;

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> ingest(
            @RequestHeader(name = "X-API-Key", required = false) String apiKey,
            @Valid @RequestBody TelemetryEventRequest body,
            HttpServletRequest request) {
        eventIngestionService.validateApiKey(apiKey);
        eventIngestionService.ingest(body);
        log.info(
                "Event received: source={} type={} event_id={} client={}",
                body.source().replaceAll("[\\r\\n\\t]", "_"),
                body.eventType().replaceAll("[\\r\\n\\t]", "_"),
                body.eventId(),
                request.getRemoteAddr());
        return ApiResponse.<Void>ok(null, request.getRequestURI()).toResponseEntity();
    }
}
