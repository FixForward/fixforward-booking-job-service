package com.fixforward.bookingjob;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BookingJobServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BookingJobServiceApplication.class, args);
    }
}
