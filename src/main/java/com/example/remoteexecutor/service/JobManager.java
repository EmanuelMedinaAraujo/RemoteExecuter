package com.example.remoteexecutor.service;

import com.example.remoteexecutor.model.ExecutionJob;
import com.example.remoteexecutor.model.ExecutionRequest;
import com.example.remoteexecutor.model.ExecutionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
@RequiredArgsConstructor
public class JobManager {

    private final Map<String, ExecutionJob> jobStore = new ConcurrentHashMap<>();
    private final Queue<String> jobQueue = new ConcurrentLinkedQueue<>();
    private final RemoteExecutor remoteExecutor;

    @Value("${executor.capacity.cpus:8}")
    private int maxCpus;

    private final AtomicInteger currentlyUsedCpus = new AtomicInteger(0);

    public String submitJob(ExecutionRequest request) {
        if (request.getCpuCount() > maxCpus) {
            throw new IllegalArgumentException("Requested CPU count " + request.getCpuCount() + 
                    " exceeds maximum capacity " + maxCpus);
        }

        String jobId = UUID.randomUUID().toString();
        ExecutionJob job = ExecutionJob.builder()
                .id(jobId)
                .script(request.getScript())
                .requiredCpus(request.getCpuCount())
                .status(ExecutionStatus.QUEUED)
                .createdAt(Instant.now())
                .build();

        jobStore.put(jobId, job);
        jobQueue.offer(jobId);

        log.info("Job {} submitted. Required CPUs: {}", jobId, request.getCpuCount());
        
        // Try starting the job immediately if resources are available
        tryScheduleNextJobs();
        
        return jobId;
    }

    public Optional<ExecutionJob> getJob(String jobId) {
        return Optional.ofNullable(jobStore.get(jobId));
    }

    public List<ExecutionJob> getAllJobs() {
        return new ArrayList<>(jobStore.values());
    }

    @Scheduled(fixedDelayString = "1000") // Run every second
    public void tryScheduleNextJobs() {
        // Look at the head of the queue without removing it yet
        String nextJobId = jobQueue.peek();
        
        while (nextJobId != null) {
            ExecutionJob job = jobStore.get(nextJobId);
            
            // Should not happen, but just in case
            if (job == null || job.getStatus() != ExecutionStatus.QUEUED) {
                jobQueue.poll(); 
                nextJobId = jobQueue.peek();
                continue;
            }

            int required = job.getRequiredCpus();
            
            // Check if we have enough capacity
            while (true) {
                int current = currentlyUsedCpus.get();
                if (current + required > maxCpus) {
                    // Not enough resources right now
                    return;
                }
                
                // Try to acquire CPUs atomically
                if (currentlyUsedCpus.compareAndSet(current, current + required)) {
                    // Successfully acquired resources
                    jobQueue.poll(); // Remove from queue
                    startJob(job);
                    break;
                }
            }
            
            // Proceed to the next job in the queue
            nextJobId = jobQueue.peek();
        }
    }

    private void startJob(ExecutionJob job) {
        job.setStatus(ExecutionStatus.IN_PROGRESS);
        job.setStartedAt(Instant.now());
        jobStore.put(job.getId(), job);
        
        log.info("Starting job {} (CPUs allocated: {}, total used: {}/{})", 
                job.getId(), job.getRequiredCpus(), currentlyUsedCpus.get(), maxCpus);

        // Execute asynchronously
        remoteExecutor.execute(job)
            .whenComplete((result, throwable) -> {
                try {
                    if (throwable != null) {
                        job.setStatus(ExecutionStatus.FAILED);
                        job.setErrorMessage(throwable.getMessage());
                        log.error("Job {} failed: {}", job.getId(), throwable.getMessage());
                    } else {
                        job.setStatus(ExecutionStatus.FINISHED);
                        log.info("Job {} finished successfully.", job.getId());
                    }
                    job.setFinishedAt(Instant.now());
                } finally {
                    // Release CPUs back to the pool
                    int remaining = currentlyUsedCpus.addAndGet(-job.getRequiredCpus());
                    log.info("Released CPUs for job {}. Total used: {}/{}", job.getId(), remaining, maxCpus);
                    
                    // Trigger scheduling of pending jobs
                    tryScheduleNextJobs();
                }
            });
    }
}
