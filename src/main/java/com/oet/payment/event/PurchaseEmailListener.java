package com.oet.payment.event;

import com.oet.payment.service.PurchaseEmailService;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the purchase confirmation only after the payment transaction commits,
 * so a rolled-back payment never produces an email. Email failures never affect the payment.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PurchaseEmailListener {

    private final PurchaseEmailService purchaseEmailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPurchaseCompleted(PurchaseCompletedEvent event) {
        try {
            purchaseEmailService.sendPurchaseConfirmation(event);
            log.info("Purchase confirmation email sent: orderId={}", event.orderId());
        } catch (MailException | MessagingException e) {
            log.error("Purchase confirmation email failed: orderId={}", event.orderId(), e);
        }
    }
}
