package com.tictactoe.gameengine.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI gameEngineOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Game Engine Service API")
                        .description("Core Tic-Tac-Toe rules engine APIs.")
                        .version("1.0.0")
                        .license(new License().name("Apache-2.0").url("https://www.apache.org/licenses/LICENSE-2.0")))
                .addServersItem(new Server().url("http://localhost:28080/api/v1"));
    }
}
