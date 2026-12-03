package com.dbu.noncafe.integration;

import com.dbu.noncafe.integration.email.OtpEmailSender;
import com.dbu.noncafe.integration.registrar.RegistrarClient;
import com.dbu.noncafe.support.TestProps;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Real PostgreSQL (Testcontainers), real Flyway migrations, real Spring Security and sessions. Only the two outside systems
 * (Registrar, email) are replaced. Skipped automatically when Docker is not available. NOT YET EXECUTED by the author.
 */
@SpringBootTest(properties = {
        "app.registrar.base-url=http://localhost:9",
        "app.registrar.api-key=test-only-key-test-only-key",
        "app.otp.hmac-secret=test-only-secret-test-only-secret-1234",
        "app.crypto.data-key=" + TestProps.TEST_DATA_KEY,
        "app.cafe.mode=mock",
        "app.finance.access-enabled=true",
        "app.uploads.dir=target/it-uploads",
        "DEMO_STAFF_PASSWORD=Demo-Passw0rd-Test-1",
        "server.servlet.session.cookie.secure=false",
        "app.otp.detailed-errors=false"
})
@ActiveProfiles("demo")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
public abstract class IntegrationTestBase {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @MockBean protected RegistrarClient registrar;
    @MockBean protected OtpEmailSender emailSender;
}
