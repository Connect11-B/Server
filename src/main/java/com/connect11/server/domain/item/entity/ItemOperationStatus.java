package com.connect11.server.domain.item.entity;

public enum ItemOperationStatus {
    ACTIVE, INSPECTION, STOPPED, RETIRED;

    public boolean canTransitionTo(ItemOperationStatus next) {
        return this != RETIRED && this != next;
    }
}
