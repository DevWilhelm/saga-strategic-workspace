package com.rin.sagasia.enums;

import java.util.List;

public enum OpportunityStage {
    OUTREACH(5),
    CALL_SETUP(10),
    MEETING(25),
    QUALIFIED(20),
    PROPOSAL(50),
    NEGOTIATION(75),
    WON(100),
    LOST(0);

    private final int defaultProbability;

    OpportunityStage(int defaultProbability) {
        this.defaultProbability = defaultProbability;
    }

    public int getDefaultProbability() {
        return defaultProbability;
    }

    public int getDefaultProbability(PipelineKind pipeline) {
        if (pipeline == PipelineKind.FA) {
            return switch (this) {
                case OUTREACH -> 5;
                case CALL_SETUP -> 10;
                case MEETING -> 25;
                case NEGOTIATION -> 60;
                case WON -> 100;
                case LOST -> 0;
                default -> 0;
            };
        }
        return switch (this) {
            case QUALIFIED -> 20;
            case PROPOSAL -> 50;
            case NEGOTIATION -> 75;
            case WON -> 100;
            case LOST -> 0;
            default -> defaultProbability;
        };
    }

    public boolean isOpen() {
        return this != WON && this != LOST;
    }

    public static List<OpportunityStage> stagesOf(PipelineKind pipeline) {
        if (pipeline == PipelineKind.FA) {
            return List.of(OUTREACH, CALL_SETUP, MEETING, NEGOTIATION, WON, LOST);
        }
        return List.of(QUALIFIED, PROPOSAL, NEGOTIATION, WON, LOST);
    }
}
