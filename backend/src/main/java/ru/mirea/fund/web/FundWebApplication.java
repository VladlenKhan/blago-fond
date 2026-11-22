package ru.mirea.fund.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class FundWebApplication {
    public static void main(String[] args) {
        SpringApplication.run(FundWebApplication.class, args);
    }
}
