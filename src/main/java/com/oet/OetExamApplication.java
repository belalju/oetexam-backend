package com.oet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.time.ZoneOffset;
import java.util.TimeZone;

@SpringBootApplication
public class OetExamApplication {

    public static void main(String[] args) {
        // Every LocalDateTime in the app and database is UTC wall-clock time, whatever the host's zone.
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.UTC));
        SpringApplication.run(OetExamApplication.class, args);
    }
}
