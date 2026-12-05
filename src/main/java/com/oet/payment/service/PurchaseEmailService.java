package com.oet.payment.service;

import com.oet.config.MailProperties;
import com.oet.payment.event.PurchaseCompletedEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Renders and sends the post-purchase confirmation email (HTML with a plain-text alternative).
 */
@Service
@RequiredArgsConstructor
public class PurchaseEmailService {

    private static final String HTML_TEMPLATE = "email/purchase-confirmation.html";
    private static final String TEXT_TEMPLATE = "email/purchase-confirmation.txt";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final JavaMailSender mailSender;
    private final TemplateEngine emailTemplateEngine;
    private final MailProperties mailProperties;

    public void sendPurchaseConfirmation(PurchaseCompletedEvent event) throws MessagingException {
        Context context = buildContext(event);
        String html = emailTemplateEngine.process(HTML_TEMPLATE, context);
        String text = emailTemplateEngine.process(TEXT_TEMPLATE, context);

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
        helper.setFrom(mailProperties.from());
        helper.setTo(event.email());
        helper.setSubject("Your OET Preparation Course is ready, %s! (Order #%s)"
                .formatted(event.firstName(), event.orderId()));
        helper.setText(text, html);
        mailSender.send(message);
    }

    private Context buildContext(PurchaseCompletedEvent event) {
        Context context = new Context(Locale.ENGLISH);
        context.setVariable("firstName", event.firstName());
        context.setVariable("userEmail", event.email());
        context.setVariable("orderId", event.orderId());
        context.setVariable("packageName", event.packageName());
        context.setVariable("profession", blankToNull(event.profession()));
        context.setVariable("purchaseDate", formatDate(event.purchasedAt()));
        context.setVariable("accessStartDate", formatDate(event.purchasedAt()));
        context.setVariable("accessEndDate", formatDate(event.accessEndsAt()));
        context.setVariable("currency", event.currency());
        context.setVariable("amountPaid", formatAmount(event.amount()));
        context.setVariable("paymentMethod", blankToNull(event.paymentMethod()));
        context.setVariable("cardLast4", event.cardLast4());
        context.setVariable("siteName", mailProperties.siteName());
        context.setVariable("supportEmail", mailProperties.supportEmail());
        context.setVariable("websiteUrl", mailProperties.websiteUrl());
        context.setVariable("loginUrl", mailProperties.loginUrl());
        return context;
    }

    // Stored times are UTC; print them as the date in the configured display zone.
    private String formatDate(LocalDateTime utcDateTime) {
        if (utcDateTime == null) {
            return null;
        }
        return utcDateTime.atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(mailProperties.displayTimeZone())
                .format(DATE_FORMAT);
    }

    private static String formatAmount(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
