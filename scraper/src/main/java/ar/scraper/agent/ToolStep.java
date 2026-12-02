package ar.scraper.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.NullNode;

import java.util.List;

public record ToolStep(List<Call> calls) {

    public ToolStep {
        calls = calls == null ? List.of() : List.copyOf(calls);
    }

    public record Call(String name, JsonNode arguments) {
        public Call {
            arguments = arguments == null ? NullNode.instance : arguments;
        }
    }
}
