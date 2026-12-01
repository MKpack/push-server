package com.zack.push.server.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class DeviceDatabaseConfiguration {
    @Bean(defaultCandidate = false, destroyMethod = "shutdown")
    public ExecutorService deviceDatabaseExecutor() {
        return new ThreadPoolExecutor(
                4, 4, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(128),
                Thread.ofPlatform().name("device-db-", 1).factory(),
                new ThreadPoolExecutor.AbortPolicy());
    }
}
