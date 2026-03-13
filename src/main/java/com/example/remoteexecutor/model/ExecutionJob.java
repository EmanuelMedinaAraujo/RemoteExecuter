package com.example.remoteexecutor.model;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ExecutionJob {
    private String id;
    private String script;
    private int requiredCpus;
    private ExecutionStatus status;
    private Instant createdAt;
    private Instant startedAt;
    private Instant finishedAt;
    private String errorMessage;
}
