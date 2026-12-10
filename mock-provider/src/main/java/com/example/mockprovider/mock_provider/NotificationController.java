package com.example.mockprovider.mock_provider;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    record NotificationRequest(String caseId, String tenantId, String caseType, String paymentReference) {
    }

    @PostMapping
    ResponseEntity<Void> receive(@RequestBody NotificationRequest request) {
        log.info("Notification case={} type={}", request.caseId(), request.caseType());
        String ref = request.paymentReference() == null
                ? ""
                : request.paymentReference().toUpperCase(Locale.ROOT);
        if (ref.startsWith("PAY-NOTIFYFAIL-")) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        return ResponseEntity.accepted().build();
    }

}
