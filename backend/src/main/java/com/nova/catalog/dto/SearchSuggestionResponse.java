package com.nova.catalog.dto;

public record SearchSuggestionResponse(String kind, String label, String slug, Long id)
        implements java.io.Serializable {}
