package com.lpu.recharge_service.config;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.*;
import java.util.List;

@Configuration
public class SwaggerConfig {
	@Bean
	public OpenAPI customOpenAPI() {
		SecurityScheme s = new SecurityScheme().name("bearerAuth").type(SecurityScheme.Type.HTTP).scheme("bearer")
				.bearerFormat("JWT");
		return new OpenAPI().servers(List.of(new Server().url("http://localhost:8080").description("API Gateway")))
				.info(new Info().title("OmniCharge — Recharge Service")
						.description("Core recharge flow. On success auto-sends notification via RabbitMQ.")
						.version("1.0"))
				.addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
				.components(new Components().addSecuritySchemes("bearerAuth", s));
	}
}