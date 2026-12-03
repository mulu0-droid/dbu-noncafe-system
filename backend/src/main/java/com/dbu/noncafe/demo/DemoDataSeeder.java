package com.dbu.noncafe.demo;

import com.dbu.noncafe.eligibility.EligibilityRules;
import com.dbu.noncafe.eligibility.EligibilityRulesRepository;
import com.dbu.noncafe.eligibility.RegistrationPeriod;
import com.dbu.noncafe.eligibility.RegistrationPeriodRepository;
import com.dbu.noncafe.staff.StaffUser;
import com.dbu.noncafe.staff.StaffUserRepository;
import com.dbu.noncafe.terms.TermsDto;
import com.dbu.noncafe.terms.TermsVersion;
import com.dbu.noncafe.terms.TermsVersionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * DEMO PROFILE ONLY. Creates fictional staff accounts, demo eligibility values, an open demo period and placeholder terms.
 * Passwords come from the DEMO_STAFF_PASSWORD environment variable (never from source code). Production never runs this:
 * the "demo" profile is refused together with "prod" by StartupGuard, and nothing here exists in the migrations.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final StaffUserRepository users;
    private final EligibilityRulesRepository rules;
    private final RegistrationPeriodRepository periods;
    private final TermsVersionRepository terms;
    private final PasswordEncoder encoder;
    private final ObjectMapper mapper;
    private final Environment env;
    private final Clock clock;

    public DemoDataSeeder(StaffUserRepository users, EligibilityRulesRepository rules, RegistrationPeriodRepository periods,
                          TermsVersionRepository terms, PasswordEncoder encoder, ObjectMapper mapper, Environment env, Clock clock) {
        this.users = users;
        this.rules = rules;
        this.periods = periods;
        this.terms = terms;
        this.encoder = encoder;
        this.mapper = mapper;
        this.env = env;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String password = env.getProperty("DEMO_STAFF_PASSWORD");
        if (password == null || password.length() < 12) {
            throw new IllegalStateException("The demo profile needs DEMO_STAFF_PASSWORD (at least 12 characters)");
        }
        Instant now = clock.instant();
        if (users.count() == 0) {
            seedStaff("demo.employee", "Demo Cafe Employee", "CAFE_EMPLOYEE", password, now);
            seedStaff("demo.employee2", "Demo Cafe Employee 2", "CAFE_EMPLOYEE", password, now);
            seedStaff("demo.manager", "Demo Cafe Manager", "CAFE_MANAGER", password, now);
            seedStaff("demo.finance", "Demo Finance Officer", "FINANCE_EMPLOYEE", password, now);
            seedStaff("demo.ict", "Demo ICT Admin", "ICT_ADMIN", password, now);
        }
        EligibilityRules r = rules.findById(1).orElseGet(EligibilityRules::new);
        if (r.allowedAcademicStatuses == null || r.allowedAcademicStatuses.isBlank()) {
            r.id = 1;
            r.allowedAcademicStatuses = "ACTIVE";          // DEMO value, not a DBU rule
            r.allowedRegistrationStatuses = "REGISTERED";  // DEMO value, not a DBU rule
            r.updatedBy = "demo-seed";
            r.updatedAt = now;
            rules.save(r);
        }
        if (periods.count() == 0) {
            periods.save(new RegistrationPeriod(UUID.randomUUID(), "DEMO Semester", "DEMO-2026-S1",
                    now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(90)), "demo-seed", now));
        }
        if (terms.count() == 0) {
            TermsDto.Content content = new TermsDto.Content(
                    List.of(new TermsDto.Section("Demo notice",
                                    List.of("These are DEMO terms for testing only. They are not legal text and not DBU policy.")),
                            new TermsDto.Section("Declaration",
                                    List.of("I confirm that the information I provide is correct (demo wording)."))),
                    Map.of());
            terms.save(new TermsVersion(UUID.randomUUID(), 1, "DEMO Terms (not legal text)", mapper.writeValueAsString(content),
                    "demo-seed", now));
        }
        log.warn("*** DEMO DATA SEEDED: fictional staff accounts exist (demo.employee, demo.manager, demo.finance, demo.ict). Never use in production. ***");
    }

    private void seedStaff(String username, String name, String role, String password, Instant now) {
        StaffUser s = new StaffUser();
        s.id = UUID.randomUUID();
        s.username = username;
        s.email = username + "@staff.demo.invalid"; // reserved TLD: nothing can be delivered outside Mailpit
        s.displayName = name;
        s.passwordHash = encoder.encode(password);
        s.role = role;
        s.enabled = true;
        s.mustChangePassword = false; // demo convenience only
        s.createdAt = now;
        s.createdBy = "demo-seed";
        users.save(s);
    }
}
