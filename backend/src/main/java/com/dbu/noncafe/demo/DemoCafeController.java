package com.dbu.noncafe.demo;

import com.dbu.noncafe.cafe.MockCafeAccessClient;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** DEMO ONLY: switch the mock Cafe system into an outage and inspect how many calls/grants happened (ICT_ADMIN). */
@RestController
@Profile("demo")
@ConditionalOnProperty(name = "app.cafe.mode", havingValue = "mock")
@RequestMapping("/api/v1/admin/demo")
public class DemoCafeController {
    public record Outage(boolean enabled) {}

    private final MockCafeAccessClient cafe;

    public DemoCafeController(MockCafeAccessClient cafe) {
        this.cafe = cafe;
    }

    @GetMapping("/cafe")
    public Map<String, Object> status() {
        return Map.of("failing", cafe.isFailing(), "totalCalls", cafe.totalCalls(), "distinctBlocks", cafe.distinctBlocks());
    }

    @PutMapping("/cafe-outage")
    public Map<String, Object> outage(@RequestBody Outage body) {
        cafe.setFailing(body.enabled());
        return status();
    }
}
