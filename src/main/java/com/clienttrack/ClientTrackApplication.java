package com.clienttrack;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ClientTrackApplication {

    static {
        // All dates and timestamps are Indian time. Set on class load so tests get it too.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    public static void main(String[] args) {
        SpringApplication.run(ClientTrackApplication.class, args);
    }
}
