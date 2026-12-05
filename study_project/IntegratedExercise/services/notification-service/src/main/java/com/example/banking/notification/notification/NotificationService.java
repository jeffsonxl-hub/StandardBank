package com.example.banking.notification.notification;

import com.example.banking.notification.message.TransferCompletedEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private NotificationRepository notificationRepository;
    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void handleTransferCompleted(TransferCompletedEvent event){
        notificationRepository.insertIfAbsent(event);
    }
}
