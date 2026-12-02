package ar.scraper.agent;

import java.util.List;

public record ChatResponse(String assistantText, List<ToolCall> toolCalls) {
    public boolean done() { return toolCalls == null || toolCalls.isEmpty(); }
}
