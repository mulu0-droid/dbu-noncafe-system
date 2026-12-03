package com.dbu.noncafe.support;

import com.dbu.noncafe.config.AppProperties;
import java.time.Duration;
import java.util.List;

public final class TestProps {
    private TestProps() {}

    /** Base64 of a fixed 32-byte string. Test-only, fake. */
    public static final String TEST_DATA_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    public static AppProperties props() { return props(false); }

    /** Fake values for tests only. */
    public static AppProperties props(boolean detailedErrors) {
        return new AppProperties(
                new AppProperties.Registrar("http://localhost:9", "test-only-key-test-only-key", false,
                        Duration.ofSeconds(3), Duration.ofSeconds(5)),
                new AppProperties.Email("no-reply@example.edu", List.of()),
                new AppProperties.Otp(6, Duration.ofMinutes(5), 3, Duration.ofSeconds(60), Duration.ofSeconds(5), 5, 3, detailedErrors,
                        "test-only-secret-test-only-secret-1234"),
                new AppProperties.Security(List.of("http://localhost:5173"), 20),
                new AppProperties.Cafe(AppProperties.CafeMode.MOCK, 3),
                new AppProperties.Finance(true),
                new AppProperties.Uploads(System.getProperty("java.io.tmpdir") + "/noncafe-test-uploads", 5_242_880L, 3),
                new AppProperties.Crypto(TEST_DATA_KEY),
                new AppProperties.Reports(List.of("reference", "studentId", "fullName", "department", "faculty", "network", "phone", "bankAccount")),
                new AppProperties.Redis(false));
    }

    public static AppProperties withEmail(AppProperties p, AppProperties.Email email) {
        return new AppProperties(p.registrar(), email, p.otp(), p.security(), p.cafe(), p.finance(), p.uploads(),
                p.crypto(), p.reports(), p.redis());
    }

    public static AppProperties withFinance(AppProperties p, boolean enabled) {
        return new AppProperties(p.registrar(), p.email(), p.otp(), p.security(), p.cafe(), new AppProperties.Finance(enabled),
                p.uploads(), p.crypto(), p.reports(), p.redis());
    }
}
