package ua.kpi.cosmocats.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InMemoryCategoryRepositoryTest {

    private final InMemoryCategoryRepository repository = new InMemoryCategoryRepository();

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3})
    void existsById_returnsTrueForMockCategories(long id) {
        assertThat(repository.existsById(id)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 4, 999})
    void existsById_returnsFalseForUnknownCategories(long id) {
        assertThat(repository.existsById(id)).isFalse();
    }
}
