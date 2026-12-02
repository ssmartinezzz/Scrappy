package ar.scraper.config;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

@JacksonComponent
class LegacyJsonNodeSerializer extends ValueSerializer<JsonNode> {

    @Override
    public void serialize(JsonNode value, JsonGenerator gen, SerializationContext ctxt) {
        gen.writeRawValue(value.toString());
    }
}
