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

    public NotificationPageResponse getNotifications(String recipientSub, int page, int size){
        long offset = (long)page*size;
        var rows = notificationRepository.findByRecipientSub(
                recipientSub,
                size+1, //多查一条用来判断是否hasNext
                offset);
        boolean hasNext = rows.size() > size;
        var items = rows.stream().limit(size).toList();
        return new NotificationPageResponse(items,page,size,hasNext);
    }
}
