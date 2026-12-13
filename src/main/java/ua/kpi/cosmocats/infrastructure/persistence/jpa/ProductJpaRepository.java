package ua.kpi.cosmocats.infrastructure.persistence.jpa;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.cosmocats.infrastructure.persistence.entity.ProductEntity;

public interface ProductJpaRepository extends JpaRepository<ProductEntity, Long> {

    /** One page of products, without the extra count query that {@code findAll(Pageable)} would run. */
    List<ProductEntity> findAllBy(Pageable pageable);
}
