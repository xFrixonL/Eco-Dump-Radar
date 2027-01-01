package com.ecodumpradar.media;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@SpringBootApplication
@EnableAspectJAutoProxy
public class MediaStorageServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MediaStorageServiceApplication.class, args);
    }
}
