package com.dbu.noncafe.terms;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/** Shape of the frontend's `Terms` type (src/types.ts). version is a string; translations are optional. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TermsDto(String version, String title, List<Section> sections, Map<String, Text> translations) {
    public record Section(String heading, List<String> paragraphs) {}

    public record Text(String title, List<Section> sections) {}

    /** What is stored in content_json. */
    public record Content(List<Section> sections, Map<String, Text> translations) {}
}
