package ua.kpi.cosmocats.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import ua.kpi.cosmocats.TestcontainersConfiguration;
import ua.kpi.cosmocats.domain.Category;
import ua.kpi.cosmocats.domain.repository.CategoryRepository;
import ua.kpi.cosmocats.infrastructure.persistence.entity.CategoryEntity;
import ua.kpi.cosmocats.infrastructure.persistence.jpa.CategoryJpaRepository;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, CategoryRepositoryAdapter.class})
class CategoryRepositoryAdapterTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private CategoryJpaRepository categoryJpaRepository;

    @Test
    void liquibaseSeedsTheThreeCategories() {
        assertThat(categoryJpaRepository.findAll())
                .extracting(CategoryEntity::toDomain)
                .containsExactlyInAnyOrder(
                        new Category(1L, "Anti-gravity toys", "Toys that keep cats busy in zero-g."),
                        new Category(2L, "Star-dust snacks", "Treats and catnip from across the galaxy."),
                        new Category(3L, "Orbital furniture", "Scratching posts and beds for life in orbit."));
    }

    @Test
    void getId_returnsTheIdOfALoadedCategory() {
        assertThat(categoryJpaRepository.findAll()).extracting(CategoryEntity::getId).containsExactlyInAnyOrder(1L, 2L, 3L);
    }

    @Test
    void existsById_isTrueForSeededCategories() {
        assertThat(categoryRepository.existsById(1L)).isTrue();
        assertThat(categoryRepository.existsById(3L)).isTrue();
    }

    @Test
    void existsById_isFalseForUnknownCategory() {
        assertThat(categoryRepository.existsById(99L)).isFalse();
    }
}
