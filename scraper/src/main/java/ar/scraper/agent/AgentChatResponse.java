package ar.scraper.agent;

import java.util.List;

public record AgentChatResponse(String assistantText, List<ReclassifyProposal> proposals,
                                TurnOutcome outcome, List<ToolStep> trace) {

    public AgentChatResponse {
        proposals = proposals == null ? List.of() : List.copyOf(proposals);
        trace = trace == null ? List.of() : List.copyOf(trace);
    }

    public static AgentChatResponse withoutTrace(String assistantText, TurnOutcome outcome) {
        return new AgentChatResponse(assistantText, List.of(), outcome, List.of());
    }
}
