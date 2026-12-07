package com.telemetry.service;

import com.telemetry.dto.AiToolCallGroupResponse;
import com.telemetry.dto.AiToolCallSummaryResponse;
import com.telemetry.entity.AiToolCall;
import com.telemetry.exception.AppException;
import com.telemetry.exception.ErrorCode;
import com.telemetry.repository.AiToolCallRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AiToolCallService {
    private final AiToolCallRepository repository;

    @Transactional
    public void record(AiToolCall aiToolCall) {
        repository.save(aiToolCall);
    }

    @Transactional(readOnly = true)
    public AiToolCallSummaryResponse summarize(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    List.of(new AppException.FieldError("from", "Phải nhỏ hơn hoặc bằng thời điểm kết thúc")));
        }
        List<AiToolCallGroupResponse> tools = repository.countByToolName(from, to).stream()
                .map(group -> new AiToolCallGroupResponse(group.getToolName(), group.getCallCount()))
                .toList();
        return new AiToolCallSummaryResponse(repository.countCalls(from, to), tools);
    }
}
