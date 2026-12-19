package com.lab;

import org.springframework.boot.SpringApplication;

/** Runs the application locally with MariaDB and RabbitMQ in containers: ./mvnw spring-boot:test-run */
public class TestLabApplication {

    static void main(String[] args) {
        SpringApplication.from(LabApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
