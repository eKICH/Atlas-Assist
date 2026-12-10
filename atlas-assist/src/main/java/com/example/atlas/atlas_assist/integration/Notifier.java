package com.example.atlas.atlas_assist.integration;

public interface Notifier {

    /** Throws NotificationException if the notification could not be delivered. */
    void caseCreated(CaseNotification notification);

}
