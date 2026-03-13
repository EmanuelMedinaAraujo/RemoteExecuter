package com.example.remoteexecutor.service;

import com.example.remoteexecutor.model.ExecutionJob;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
public class RemoteExecutor {

    @Value("${executor.ssh.host}")
    private String host;

    @Value("${executor.ssh.port}")
    private int port;

    @Value("${executor.ssh.username}")
    private String username;

    @Value("${executor.ssh.password:}")
    private String password;

    @Value("${executor.ssh.private-key:}")
    private String privateKeyPath;

    private Session cachedSession;
    private final Object sessionLock = new Object();
    private int activeJobs = 0;

    private Session getSession() throws Exception {
        synchronized (sessionLock) {
            if (cachedSession != null && cachedSession.isConnected()) {
                activeJobs++;
                return cachedSession;
            }

            log.info("Establishing new SSH session to {}@{}", username, host);
            JSch jsch = new JSch();

            if (privateKeyPath != null && !privateKeyPath.isEmpty()) {
                jsch.addIdentity(privateKeyPath);
            }

            cachedSession = jsch.getSession(username, host, port);

            if (password != null && !password.isEmpty()) {
                cachedSession.setPassword(password);
            }

            // For simplicity, bypass host key checking (not recommended for production)
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            cachedSession.setConfig(config);

            log.debug("Connecting SSH session...");
            cachedSession.connect(10000); // 10s timeout
            log.debug("SSH session connected successfully.");

            activeJobs++;
            return cachedSession;
        }
    }

    private void releaseSession() {
        synchronized (sessionLock) {
            activeJobs--;
            if (activeJobs == 0 && cachedSession != null && cachedSession.isConnected()) {
                log.info("No more active jobs. Disconnecting cached SSH session.");
                cachedSession.disconnect();
                cachedSession = null;
            }
        }
    }

    @Async
    public CompletableFuture<Void> execute(ExecutionJob job) {
        log.info("Executing job {} on remote host {}", job.getId(), host);
        Session session = null;
        ChannelExec channel = null;

        try {
            session = getSession();
            log.debug("Session retrieved for job {}", job.getId());

            channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(job.getScript());

            // Since we don't care about output, we can simply redirect or ignore it.
            // But we might want to read it briefly to ensure the command finishes cleanly.
            InputStream in = channel.getInputStream();
            InputStream err = channel.getErrStream();

            channel.connect();

            // Wait for completion
            byte[] tmp = new byte[1024];
            while (true) {
                while (in.available() > 0) {
                    int i = in.read(tmp, 0, 1024);
                    if (i < 0) break;
                    // Ignoring standard output. May be used later.
                }
                while (err.available() > 0) {
                    int i = err.read(tmp, 0, 1024);
                    if (i < 0) break;
                    // Ignoring error output for now. May be used later.
                }

                if (channel.isClosed()) {
                    if (in.available() > 0) continue;
                    log.debug("exit-status for job {}: {}", job.getId(), channel.getExitStatus());
                    break;
                }

                try {
                    Thread.sleep(500);
                } catch (Exception ee) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Thread interrupted while waiting for command execution", ee);
                }
            }

            int exitStatus = channel.getExitStatus();
            if (exitStatus != 0) {
                throw new RuntimeException("Script executed with non-zero exit code: " + exitStatus);
            }

            return CompletableFuture.completedFuture(null);

        } catch (Exception e) {
            log.error("Error executing job {}: {}", job.getId(), e.getMessage());
            CompletableFuture<Void> future = new CompletableFuture<>();
            future.completeExceptionally(e);
            return future;
        } finally {
            if (channel != null && channel.isConnected()) {
                channel.disconnect();
            }
            if (session != null) {
                releaseSession();
            }
        }
    }

    @PreDestroy
    public void cleanup() {
        synchronized (sessionLock) {
            if (cachedSession != null && cachedSession.isConnected()) {
                log.info("Disconnecting cached SSH session during shutdown...");
                cachedSession.disconnect();
                cachedSession = null;
            }
        }
    }
}