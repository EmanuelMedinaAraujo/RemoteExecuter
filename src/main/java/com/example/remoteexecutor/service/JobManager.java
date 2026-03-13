package com.example.remoteexecutor.service;

import com.example.remoteexecutor.model.ExecutionJob;
import com.example.remoteexecutor.model.ExecutionRequest;
import com.example.remoteexecutor.model.ExecutionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.concurrent.atomic.AtomicReference;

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
    private final AtomicReference<ManagerState> currentState = new AtomicReference<>(ManagerState.WAITING_FOR_JOBS);

    public enum ManagerState {
        WAITING_FOR_JOBS,
        EXECUTING_JOBS,
        WAITING_FOR_RESOURCES
    }

    public ManagerState getCurrentState() {
        return currentState.get();
    }

    public String submitJob(ExecutionRequest request) {
        String jobId = UUID.randomUUID().toString();
        
        if (request.getCpuCount() > maxCpus) {
            ExecutionJob job = ExecutionJob.builder()
                    .id(jobId)
                    .script(request.getScript())
                    .requiredCpus(request.getCpuCount())
                    .status(ExecutionStatus.FAILED)
                    .errorMessage("Requested CPU count " + request.getCpuCount() + " exceeds maximum capacity " + maxCpus)
                    .createdAt(Instant.now())
                    .finishedAt(Instant.now())
                    .build();
            jobStore.put(jobId, job);
            log.warn("Job {} failed immediately: requested {} CPUs, max is {}", jobId, request.getCpuCount(), maxCpus);

            throw new IllegalArgumentException("Requested CPU count " + request.getCpuCount() +
                    " exceeds maximum capacity " + maxCpus);
        }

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

    public synchronized void tryScheduleNextJobs() {
        while (true) {
            String nextJobId = jobQueue.peek();
            if (nextJobId == null) {
                if (currentlyUsedCpus.get() > 0) {
                    changeState(ManagerState.EXECUTING_JOBS);
                } else {
                    changeState(ManagerState.WAITING_FOR_JOBS);
                }
                return;
            }

            ExecutionJob job = jobStore.get(nextJobId);
            
            // Should not happen, but just in case
            if (job == null || job.getStatus() != ExecutionStatus.QUEUED) {
                jobQueue.poll(); 
                continue;
            }

            int required = job.getRequiredCpus();
            
            // Try to acquire CPUs atomically
            while (true) {
                int current = currentlyUsedCpus.get();
                if (current + required > maxCpus) {
                    changeState(ManagerState.WAITING_FOR_RESOURCES);
                    return; // Not enough capacity
                }
                
                if (currentlyUsedCpus.compareAndSet(current, current + required)) {
                    break;
                }
            }

            // Successfully acquired resources
            jobQueue.poll();
            startJob(job);
        }
    }

    private void changeState(ManagerState newState) {
        ManagerState oldState = currentState.getAndSet(newState);
        if (oldState != newState) {
            log.info("JobManager state changed from {} to {}", oldState, newState);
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
