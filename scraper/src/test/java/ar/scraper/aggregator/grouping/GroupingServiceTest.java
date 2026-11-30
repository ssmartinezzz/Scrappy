package ar.scraper.aggregator.grouping;

import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static ar.scraper.aggregator.grouping.GroupingTestFixtures.product;
import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation & Grouping")
@Feature("Grouping")
@Story("Group assembly")
@DisplayName("GroupingService — group assembly")
class GroupingServiceTest {

    @Test
    void anEmptySubGroupIsNeverReturned() {
        Product a = product("A", "Air Max 90", "Nike", "Zapatilla", 100);
        Product b = product("B", "Air Max 90", "Nike", "Zapatilla", 90);
        JaccardSimilarity emptyAmongThem = new JaccardSimilarity() {
            @Override
            List<List<Product>> subAgruparPorJaccard(List<Product> productos) {
                return List.of(List.of(), productos);
            }
        };
        GroupingService grouping = new GroupingService(new ProductIdentity(), emptyAmongThem);

        assertThat(grouping.agrupar(List.of(a, b), false)).hasSize(1);
    }
}
