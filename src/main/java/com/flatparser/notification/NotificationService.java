package com.flatparser.notification;

import com.flatparser.model.NotificationEvent;

public interface NotificationService {

    void notify(NotificationEvent event);
}
