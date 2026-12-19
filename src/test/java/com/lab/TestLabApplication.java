package com.lab;

import org.springframework.boot.SpringApplication;

/** Lance l'application en local avec MariaDB et RabbitMQ en conteneurs : ./mvnw spring-boot:test-run */
public class TestLabApplication {

    public static void main(String[] args) {
        SpringApplication.from(LabApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
