package com.dbu.noncafe.terms;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Versioned Terms. A new version never overwrites an old one: acceptance is recorded against a specific version. */
@Service
public class TermsService {
    private final TermsVersionRepository repository;
    private final ObjectMapper mapper;
    private final AuditService audit;
    private final Clock clock;

    public TermsService(TermsVersionRepository repository, ObjectMapper mapper, AuditService audit, Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<Integer> currentVersionNumber() {
        return repository.findFirstByOrderByVersionDesc().map(t -> t.version);
    }

    @Transactional(readOnly = true)
    public TermsDto current() {
        TermsVersion t = repository.findFirstByOrderByVersionDesc()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "No terms have been published yet."));
        return toDto(t);
    }

    @Transactional(readOnly = true)
    public List<TermsDto> all() {
        return repository.findAllByOrderByVersionDesc().stream().map(this::toDto).toList();
    }

    @Transactional
    public TermsDto publish(String title, List<TermsDto.Section> sections, Map<String, TermsDto.Text> translations,
                            String actorId, String ip) {
        if (title == null || title.isBlank() || sections == null || sections.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Title and at least one section are required.");
        }
        int next = repository.findFirstByOrderByVersionDesc().map(t -> t.version + 1).orElse(1);
        String json;
        try {
            json = mapper.writeValueAsString(new TermsDto.Content(sections, translations));
        } catch (JsonProcessingException e) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Terms content could not be saved.");
        }
        TermsVersion saved = repository.save(new TermsVersion(UUID.randomUUID(), next, title.trim(), json, actorId, clock.instant()));
        audit.record("STAFF", actorId, "TERMS_PUBLISHED", "SUCCESS", "version " + next, ip, "CONFIG", String.valueOf(next));
        return toDto(saved);
    }

    private TermsDto toDto(TermsVersion t) {
        try {
            TermsDto.Content c = mapper.readValue(t.contentJson, TermsDto.Content.class);
            return new TermsDto(String.valueOf(t.version), t.title, c.sections(), c.translations());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored terms are not valid JSON (version " + t.version + ")", e);
        }
    }
}
