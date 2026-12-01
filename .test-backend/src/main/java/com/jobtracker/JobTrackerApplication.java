package com.jobtracker;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class JobTrackerApplication {
    @org.springframework.context.annotation.Bean java.time.Clock clock() { return java.time.Clock.systemUTC(); }
    public static void main(String[] args) { SpringApplication.run(JobTrackerApplication.class, args); }
}
