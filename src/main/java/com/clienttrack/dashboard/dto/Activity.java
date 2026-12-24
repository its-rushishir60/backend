package com.clienttrack.dashboard.dto;

import com.clienttrack.activity.entity.ActivityType;

import java.time.LocalDateTime;

public record Activity(Long id, ActivityType type, String description, Long clientId, String clientName,
                       LocalDateTime createdAt) {
}
