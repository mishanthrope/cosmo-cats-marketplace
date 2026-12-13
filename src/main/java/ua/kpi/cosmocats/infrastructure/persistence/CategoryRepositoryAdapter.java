package ua.kpi.cosmocats.infrastructure.persistence;

import org.springframework.stereotype.Repository;
import ua.kpi.cosmocats.domain.repository.CategoryRepository;
import ua.kpi.cosmocats.infrastructure.persistence.jpa.CategoryJpaRepository;

/**
 * Implements the domain {@link CategoryRepository} port with Spring Data JPA.
 */
@Repository
public class CategoryRepositoryAdapter implements CategoryRepository {

    private final CategoryJpaRepository jpaRepository;

    public CategoryRepositoryAdapter(CategoryJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public boolean existsById(Long id) {
        return jpaRepository.existsById(id);
    }
}
