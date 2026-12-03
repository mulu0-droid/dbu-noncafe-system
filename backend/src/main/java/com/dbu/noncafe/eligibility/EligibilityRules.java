package com.dbu.noncafe.eligibility;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The single editable rule set. Values are configuration, NOT confirmed DBU policy. */
@Entity
@Table(name = "eligibility_rules")
public class EligibilityRules {
    @Id public Integer id = 1;
    @Column(name = "allowed_academic_statuses", nullable = false) public String allowedAcademicStatuses = "";
    @Column(name = "allowed_registration_statuses", nullable = false) public String allowedRegistrationStatuses = "";
    @Column(name = "min_academic_year") public Integer minAcademicYear;
    @Column(name = "max_academic_year") public Integer maxAcademicYear;
    @Column(nullable = false) public int version = 1;
    @Column(name = "updated_by") public String updatedBy;
    @Column(name = "updated_at") public Instant updatedAt;

    public EligibilityRules() {}

    public static List<String> parse(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(",")).map(s -> s.trim().toUpperCase(Locale.ROOT)).filter(s -> !s.isEmpty()).toList();
    }

    public List<String> academicStatuses() { return parse(allowedAcademicStatuses); }

    public List<String> registrationStatuses() { return parse(allowedRegistrationStatuses); }
}
