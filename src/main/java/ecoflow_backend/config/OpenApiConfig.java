package ecoflow_backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String METRICS_API_KEY_SCHEME = "MetricsApiKey";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(METRICS_API_KEY_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name(SecurityConfig.API_KEY_HEADER)))
                .info(new Info()
                        .title("EcoFlow API - Monitoreo Energético IoT")
                        .version("1.0.0")
                        .description("API RESTful para el registro de telemetría eléctrica, cálculo de potencia (W) y acumulación energética (kWh).")
                        .contact(new Contact()
                                .name("Equipo EcoFlow")
                                .email("soporte@ecoflow.local"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://springdoc.org")));
    }
}