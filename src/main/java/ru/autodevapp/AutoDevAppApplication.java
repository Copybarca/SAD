package ru.autodevapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Запускает backend для хранения задач и истории действий агентов.
 */
@SpringBootApplication
public class AutoDevAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(AutoDevAppApplication.class, args);
    }
}
