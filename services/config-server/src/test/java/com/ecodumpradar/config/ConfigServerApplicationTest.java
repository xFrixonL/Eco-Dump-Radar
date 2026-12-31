package com.ecodumpradar.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "server.port=0",
        "eureka.client.enabled=false"
})
class ConfigServerApplicationTest {

    @Test
    void contextLoads() {
    }
}
