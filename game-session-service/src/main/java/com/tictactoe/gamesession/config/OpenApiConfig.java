package com.tictactoe.gamesession.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI gameSessionOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Game Session Service API")
                        .description("Session orchestration and simulation APIs for automated games.")
                        .version("1.0.0")
                        .license(new License().name("Apache-2.0").url("https://www.apache.org/licenses/LICENSE-2.0")))
                .addServersItem(new Server().url("http://localhost:28081/api/v1"));
    }
}
