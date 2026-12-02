package ar.scraper.agent;

import com.fasterxml.jackson.databind.JsonNode;

public interface CatalogTool {
    ToolSpec spec();
    ToolResult execute(JsonNode args);
}
