package ar.scraper.testsupport;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.qameta.allure.Step;

public final class AllureSteps {

    private AllureSteps() {
    }

    @Step("Serialize response body to JSON")
    public static JsonNode toJson(Object body) {
        return new ObjectMapper().valueToTree(body);
    }
}
