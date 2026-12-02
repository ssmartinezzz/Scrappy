package ar.scraper.agent;

import java.util.List;

public interface ChatProvider {

    ChatResponse next(List<ChatMessage> history, List<ToolSpec> tools, String model);

    List<String> listModels();
}
