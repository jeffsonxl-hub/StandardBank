package com.example.banking.notification.notification;

import java.util.List;

public record NotificationPageResponse(
        List<NotificationResponse> items,
        int page,
        int size,
        boolean hasNext
) {
}
