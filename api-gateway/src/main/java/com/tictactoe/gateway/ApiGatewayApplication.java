package com.tictactoe.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@Slf4j
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        log.info("Starting API Gateway Application");
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

}
