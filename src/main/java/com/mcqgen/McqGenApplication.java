package com.mcqgen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class McqGenApplication {
    public static void main(String[] args) {
        SpringApplication.run(McqGenApplication.class, args);
    }
}
