package com.dbu.mockregistrar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/** This service serves FICTIONAL data. It refuses to start in a production profile. */
@Component
public class DemoGuard {
    private static final Logger log = LoggerFactory.getLogger(DemoGuard.class);

    public DemoGuard(Environment env) {
        if (env.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("The Mock Registrar must never run with the prod profile.");
        }
        log.warn("*** MOCK REGISTRAR: serving FICTIONAL demo students only. Not connected to any DBU system. ***");
    }
}
