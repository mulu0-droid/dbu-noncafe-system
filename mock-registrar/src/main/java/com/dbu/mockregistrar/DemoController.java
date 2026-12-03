package com.dbu.mockregistrar;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Demo-only test controls (protected by the same API key). The real Registrar has nothing like this. */
@RestController
@RequestMapping("/demo")
public class DemoController {
    public record OutageRequest(boolean enabled) {}

    private final DemoState state;

    public DemoController(DemoState state) {
        this.state = state;
    }

    @GetMapping("/outage")
    public Map<String, Boolean> get() {
        return Map.of("enabled", state.outage());
    }

    @PutMapping("/outage")
    public Map<String, Boolean> set(@RequestBody OutageRequest body) {
        state.setOutage(body.enabled());
        return Map.of("enabled", state.outage());
    }
}
