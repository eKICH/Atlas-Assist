package com.example.mockprovider.mock_provider;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    @GetMapping("/{reference}")
    ResponseEntity<PaymentResult> lookup(@PathVariable String reference,
            @RequestParam String accountNumber)
            throws InterruptedException {
        log.info("Lookup reference={} account={}", reference, accountNumber);
        String ref = reference.toUpperCase(Locale.ROOT);

        if (ref.startsWith("PAY-DOWN-")) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        if (ref.startsWith("PAY-SLOW-")) {
            Thread.sleep(5000); // longer than Atlas's 2s read timeout
            return ok(reference, "APPLIED", "TKN-" + reference);
        }
        if (ref.startsWith("PAY-OK-")) {
            return ok(reference, "APPLIED", "TKN-" + reference);
        }
        if (ref.startsWith("PAY-NOTOKEN-")) {
            return ok(reference, "APPLIED", null);
        }
        if (ref.startsWith("PAY-PENDING-")) {
            return ok(reference, "PENDING", null);
        }
        if (ref.startsWith("PAY-REVERSED-")) {
            return ok(reference, "REVERSED", null);
        }
        return ResponseEntity.notFound().build();
    }

    private static ResponseEntity<PaymentResult> ok(String reference, String status, String token) {
        return ResponseEntity.ok(new PaymentResult(reference, status, token));
    }

}
