package loan.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Optional metadata for the generated spec. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI loanApiInfo() {
        return new OpenAPI().info(new Info()
                .title("Loan Management API")
                .version("0.1.0")
                .description("""
                        Prototype for simulating loan scenarios: create a loan, then generate its
                        repayment schedule (annuity, equal-principal, or bullet).

                        Quick tour: expand **POST /api/loans**, press *Try it out* (the body is a
                        valid example), *Execute* to create loan #1, then open
                        **GET /api/loans/{id}/schedule** with id=1 to see the plan — switch `format`
                        to `csv` or `pdf` to download it. **POST /api/loans/simulate** does the same
                        without saving."""));
    }
}
