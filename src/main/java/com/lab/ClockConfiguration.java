package com.lab;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** L'heure vient toujours de ce Clock injecté (JAVA-009) ; les tests le remplacent par Clock.fixed(...). */
@Configuration(proxyBeanMethods = false)
class ClockConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
