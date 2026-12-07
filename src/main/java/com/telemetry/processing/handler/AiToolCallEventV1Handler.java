package com.telemetry.processing.handler;

import com.telemetry.entity.AiToolCall;
import com.telemetry.entity.RawEvent;
import com.telemetry.processing.EventHandler;
import com.telemetry.processing.EventPayloadException;
import com.telemetry.service.AiToolCallService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class AiToolCallEventV1Handler implements EventHandler {
    public static final String EVENT_TYPE = "ai.tool_call";
    public static final int SCHEMA_VERSION = 1;

    private final ObjectMapper objectMapper;
    private final AiToolCallService aiToolCallService;

    @Override
    public String getEventTypeAndSchemaVersion() {
        return EventHandler.keyFor(EVENT_TYPE, SCHEMA_VERSION);
    }

    @Override
    public void handle(RawEvent event) {
        AiToolCallPayload payload;
        try {
            payload = objectMapper
                    .readerFor(AiToolCallPayload.class)
                    .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(event.getPayload());
        } catch (JacksonException exception) {
            throw new EventPayloadException("Payload does not match ai.tool_call schema version 1", exception);
        }

        if (payload.toolName() == null || payload.toolName().isBlank()) {
            throw new EventPayloadException("ai.tool_call payload requires toolName");
        }
        if (payload.toolName().length() > 100) {
            throw new EventPayloadException("ai.tool_call toolName exceeds its maximum length");
        }

        aiToolCallService.record(AiToolCall.builder()
                .toolName(payload.toolName())
                .occurredAt(event.getOccurredAt())
                .build());
    }

    private record AiToolCallPayload(String toolName) {}
}
