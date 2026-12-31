package com.orquestralog;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class OrquestraLogApplication {
    public static void main(String[] args) { SpringApplication.run(OrquestraLogApplication.class, args); }
    @Bean Clock clock() { return Clock.systemUTC(); }
}
