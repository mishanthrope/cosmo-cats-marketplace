package ua.kpi.cosmocats.infrastructure;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;
import ua.kpi.cosmocats.domain.Category;
import ua.kpi.cosmocats.domain.repository.CategoryRepository;

/**
 * In-memory category storage with mock data. Replaced by a database in later labs.
 */
@Repository
public class InMemoryCategoryRepository implements CategoryRepository {

    private final Map<Long, Category> categories = new ConcurrentHashMap<>();

    public InMemoryCategoryRepository() {
        mockCategories().forEach(category -> categories.put(category.id(), category));
    }

    @Override
    public boolean existsById(Long id) {
        return categories.containsKey(id);
    }

    private static List<Category> mockCategories() {
        return List.of(
                new Category(1L, "Anti-gravity toys", "Toys that keep cats busy in zero-g."),
                new Category(2L, "Star-dust snacks", "Treats and catnip from across the galaxy."),
                new Category(3L, "Orbital furniture", "Scratching posts and beds for life in orbit."));
    }
}
