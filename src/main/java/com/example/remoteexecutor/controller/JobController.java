package com.example.remoteexecutor.controller;

import com.example.remoteexecutor.model.ExecutionJob;
import com.example.remoteexecutor.model.ExecutionRequest;
import com.example.remoteexecutor.model.ExecutionStatus;
import com.example.remoteexecutor.service.JobManager;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobManager jobManager;

    @PostMapping
    public ResponseEntity<String> submitJob(@RequestBody ExecutionRequest request) {
        if (request == null || request.getScript() == null || request.getScript().trim().isEmpty()) {
            return ResponseEntity.badRequest().body("Script is required.");
        }

        if (request.getCpuCount() <= 0) {
            return ResponseEntity.badRequest().body("CPU count must be greater than 0.");
        }

        try {
            String jobId = jobManager.submitJob(request);
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(jobId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<List<ExecutionJob>> getAllJobs() {
        return ResponseEntity.ok(jobManager.getAllJobs());
    }

    @GetMapping("/state")
    public ResponseEntity<JobManager.ManagerState> getManagerState() {
        return ResponseEntity.ok(jobManager.getCurrentState());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ExecutionStatus> getJobStatus(@PathVariable String id) {
        Optional<ExecutionJob> jobOptional = jobManager.getJob(id);

        return jobOptional
                .map(job -> ResponseEntity.ok(job.getStatus()))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/details")
    public ResponseEntity<ExecutionJob> getJobDetails(@PathVariable String id) {
        Optional<ExecutionJob> jobOptional = jobManager.getJob(id);

        return jobOptional
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
