package com.dbu.noncafe.config;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/** Refuses to start in production with demo/development-only settings. Fail early, not silently. */
@Component
public class StartupGuard {

    public StartupGuard(AppProperties props, Environment env) {
        if (!env.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }
        require(!props.registrar().allowInsecureHttp(), "REGISTRAR_ALLOW_INSECURE_HTTP must be false in prod");
        require(props.registrar().baseUrl() != null && props.registrar().baseUrl().startsWith("https://"),
                "REGISTRAR_BASE_URL must be https in prod");
        require(!props.otp().detailedErrors() || env.getProperty("app.allow-detailed-otp-errors", Boolean.class, false),
                "OTP detailed errors are off by default in prod (they reveal which IDs exist)");
        require(env.getProperty("server.servlet.session.cookie.secure", Boolean.class, true),
                "COOKIE_SECURE must be true in prod");
        require(!env.getProperty("springdoc.swagger-ui.enabled", Boolean.class, false),
                "SWAGGER_ENABLED must be false in prod");
        require(!env.acceptsProfiles(Profiles.of("demo", "dev")), "demo/dev profiles must not be active in prod");
        require(props.cafe().mode() != AppProperties.CafeMode.MOCK, "CAFE_MODE must not be mock in prod");
        require(env.getProperty("DEMO_STAFF_PASSWORD") == null, "demo staff password must not be set in prod");
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new IllegalStateException("Unsafe production configuration: " + message);
        }
    }
}
