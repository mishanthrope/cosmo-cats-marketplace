package ua.kpi.cosmocats.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import ua.kpi.cosmocats.domain.Category;

/**
 * Row of the {@code categories} table. Categories are seeded by Liquibase and are read-only for the app.
 */
@Entity
@Table(name = "categories")
public class CategoryEntity {

    @Id
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    protected CategoryEntity() {
        // for JPA
    }

    public Long getId() {
        return id;
    }

    public Category toDomain() {
        return new Category(id, name, description);
    }
}
