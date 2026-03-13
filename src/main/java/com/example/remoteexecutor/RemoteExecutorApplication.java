package com.example.remoteexecutor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling // To handle pending queue checking
public class RemoteExecutorApplication {

    public static void main(String[] args) {
        SpringApplication.run(RemoteExecutorApplication.class, args);
    }

}
