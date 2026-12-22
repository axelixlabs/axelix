package com.axelixlabs.playground.greeting;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.inmemory.InMemoryLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;

/**
 * A Spring Boot 4 WebFlux service used as an Axelix playground.
 */
@SpringBootApplication
@EnableCaching
@EnableSchedulerLock(defaultLockAtMostFor = "PT1M")
public class GreetingServiceApplication {

    @Bean
    LockProvider lockProvider() {
        return new InMemoryLockProvider();
    }

    public static void main(String[] args) {
        SpringApplication.run(GreetingServiceApplication.class, args);
    }
}
