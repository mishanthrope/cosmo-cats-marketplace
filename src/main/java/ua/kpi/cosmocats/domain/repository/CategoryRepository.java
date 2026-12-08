package ua.kpi.cosmocats.domain.repository;

/**
 * Storage port for categories.
 */
public interface CategoryRepository {

    boolean existsById(Long id);
}
