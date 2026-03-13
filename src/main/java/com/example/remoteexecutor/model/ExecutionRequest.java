package com.example.remoteexecutor.model;

import lombok.Data;

@Data
public class ExecutionRequest {
    private String script;
    private int cpuCount;
}
