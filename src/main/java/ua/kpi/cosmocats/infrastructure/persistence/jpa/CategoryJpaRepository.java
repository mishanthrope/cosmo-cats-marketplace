package ua.kpi.cosmocats.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.cosmocats.infrastructure.persistence.entity.CategoryEntity;

public interface CategoryJpaRepository extends JpaRepository<CategoryEntity, Long> {
}
