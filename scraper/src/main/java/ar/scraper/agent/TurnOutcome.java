package ar.scraper.agent;

import com.fasterxml.jackson.annotation.JsonValue;

public enum TurnOutcome {
    COMPLETE("complete"),
    CAPABILITY("capability"),
    UNGROUNDED("ungrounded"),
    EXHAUSTED("exhausted");

    private final String wire;

    TurnOutcome(String wire) {
        this.wire = wire;
    }

    @JsonValue
    public String wire() {
        return wire;
    }
}
