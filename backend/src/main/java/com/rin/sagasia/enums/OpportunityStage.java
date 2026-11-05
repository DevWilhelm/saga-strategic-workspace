package com.rin.sagasia.enums;

public enum OpportunityStage {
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

    public boolean isOpen() {
        return this == QUALIFIED || this == PROPOSAL || this == NEGOTIATION;
    }
}

