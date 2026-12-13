package ua.kpi.cosmocats;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CosmoCatsMarketplaceApplicationTests {

    @Test
    void contextLoads() {
        // Also proves that the Liquibase schema matches the entities (ddl-auto=validate).
    }
}
