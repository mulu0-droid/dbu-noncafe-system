package com.dbu.noncafe.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info()
                .title("DBU Non-Cafe Registration API")
                .version("0.1.0")
                .description("Session-cookie authenticated API. Mutating requests need the X-XSRF-TOKEN header "
                        + "(obtain it from GET /api/v1/auth/csrf)."));
    }
}
