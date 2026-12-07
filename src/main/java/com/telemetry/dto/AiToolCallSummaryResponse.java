package com.telemetry.dto;

import java.util.List;

public record AiToolCallSummaryResponse(Long totalCalls, List<AiToolCallGroupResponse> tools) {}
