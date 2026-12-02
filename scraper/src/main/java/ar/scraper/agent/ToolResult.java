package ar.scraper.agent;

public record ToolResult(String toolCallId, String content, boolean isError) {

    public static ToolResult ok(String toolCallId, String content) {
        return new ToolResult(toolCallId, content, false);
    }

    public static ToolResult error(String toolCallId, String content) {
        return new ToolResult(toolCallId, content, true);
    }
}
