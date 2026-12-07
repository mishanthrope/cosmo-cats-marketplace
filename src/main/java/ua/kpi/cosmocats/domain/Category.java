package ua.kpi.cosmocats.domain;

/**
 * A group of related products, e.g. "Anti-gravity toys" or "Star-dust snacks".
 */
public record Category(Long id, String name, String description) {
}
