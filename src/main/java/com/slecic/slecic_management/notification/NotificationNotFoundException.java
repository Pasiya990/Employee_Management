
package com.slecic.slecic_management.notification;

import com.slecic.slecic_management.common.exception.MissingResource;

public class NotificationNotFoundException extends MissingResource {

    public NotificationNotFoundException() {
        super("Notification not found");
    }
}
