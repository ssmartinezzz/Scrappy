package ar.scraper.agent;

import java.util.List;

public record ConversationTurn(Role role, String text, List<ToolStep> trace) {

    public ConversationTurn {
        trace = trace == null ? List.of() : List.copyOf(trace);
    }

    public static ConversationTurn user(String text) {
        return new ConversationTurn(Role.USER, text, List.of());
    }

    public static ConversationTurn assistant(String text, List<ToolStep> trace) {
        return new ConversationTurn(Role.ASSISTANT, text, trace);
    }
}
