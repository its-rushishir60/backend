package com.clienttrack.client.dto;

import com.clienttrack.activity.entity.ActivityType;
import com.clienttrack.activity.entity.ClientActivityLog;

import java.time.LocalDateTime;

public record ActivityResponse(Long id, ActivityType type, String description, LocalDateTime createdAt) {

    public static ActivityResponse from(ClientActivityLog a) {
        return new ActivityResponse(a.getId(), a.getActivityType(), a.getDescription(), a.getCreatedAt());
    }
}
