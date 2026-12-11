package com.carworkshop.config;

import com.carworkshop.controller.ApiHeaders;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI (bonus, step D7): http://localhost:8080/swagger-ui.html lists every REST endpoint under /api
 * and lets you try them. Every operation gets the {@code X-User-Id} header field, so you can act as any
 * demo user (admin1, reception1, finance1, parts1, engine1, body1, electric1).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI workshopOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Car Repair Workshop API")
                .version("1.0")
                .description("Team 10, CP2 final project. Customers, appointments, repair orders, spare parts, "
                        + "quotes, invoices, payments, mechanic pay and the audit log. Say who you are with the "
                        + ApiHeaders.CURRENT_USER + " header on every call; the services check the user's role."));
    }

    @Bean
    public OperationCustomizer currentUserHeader() {
        return (operation, handlerMethod) -> operation.addParametersItem(new HeaderParameter()
                .name(ApiHeaders.CURRENT_USER)
                .description("Username of the demo user making the request, e.g. reception1. Every call needs it, reads included (403 without it)")
                .required(true)
                .schema(new StringSchema()._default("admin1")));
    }
}
