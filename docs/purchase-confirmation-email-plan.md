# Purchase Confirmation Email: Implementation Plan

> On approval, copy this file to `docs/purchase-confirmation-email-plan.md` so it can be implemented in a separate session.

## Context
When a user buys a pricing package (SSLCommerz), nothing tells them it worked. We want to send the confirmation email from `OET_Practice_Purchase Email-1.docx` once per successful (VALID) payment. It will be an HTML email with a plain-text fallback, built from Thymeleaf templates.

## Verified codebase facts
- `src/main/java/com/oet/auth/service/EmailService.java` sends one plain-text email: `@Async sendVerificationEmail`, using `JavaMailSender`, `@Value app.mail.from` and `app.frontend.base-url`. There are no templates and no Thymeleaf yet.
- `src/main/java/com/oet/config/AsyncConfig.java` has `@EnableAsync` and uses the default executor.
- `src/main/java/com/oet/payment/service/OrderValidationService.java`:
  - `markPaid(Payment, SslCommerzValidationResponse)` sets the status to VALID or ON_HOLD and `validatedAt = now()`.
  - Only for VALID does it call `recordPaymentOnUser(payment)`, which sets `user.packageExpirationDate = validatedAt + accessDays`.
  - `markPaid` always runs inside `updateIfPending(...)`, a `TransactionTemplate` that holds a row lock and checks `isFinal()`. So it runs **exactly once per payment**, whether the redirect or the IPN arrives first.
- `spring.jpa.open-in-view=false` and `Payment.user` is LAZY. An async listener must therefore get plain values, not entities.
- `SslCommerzValidationResponse` (`payment/dto/`) has `card_type` and `card_brand` but **not `card_no`**. The SSLCommerz validation API returns `card_no` masked, e.g. `432149XXXXXX0667`. For mobile banking it may be empty or not a card number.
- `User.profession` exists and can be null. `Payment` has `transactionId`, `amount`, `currency`, `cardType`, `validatedAt` and `pricingPackage` (EAGER, with `name`, `accessDays`).
- Tests are plain Mockito (`OrderValidationServiceTest` builds the service by hand in `setUp()` and mocks `TransactionTemplate.execute`).

## Placeholder mapping
| Template | Source |
|---|---|
| first_name, user_email | `user.firstName`, `user.email` |
| order_id | `payment.transactionId` |
| purchase_date, access_start_date | `payment.validatedAt` (format `dd MMM yyyy`) |
| access_end_date | `validatedAt + pricingPackage.accessDays` (same value as `user.packageExpirationDate`) |
| course/package/plan_name | `pricingPackage.name` |
| profession | `user.profession`. If null, leave out the line. |
| currency, amount_paid | `payment.currency`, `payment.amount` (2 decimals) |
| payment_method | `payment.cardType` (e.g. "VISA-Dutch Bangla", "BKASH-BKash") |
| card_last4 | last 4 digits of `card_no` if they are digits, else null. If null, leave out "ending in …". |
| site_name, support_email, website_url | new config `app.mail.site-name`, `app.mail.support-email`, `app.mail.website-url` |
| login_url | `${app.frontend.base-url}/login` |

## Steps

### 1. Dependency and config
- `pom.xml`: add `spring-boot-starter-thymeleaf`. In `application.yml` set `spring.thymeleaf.check-template-location: false` so the app does not warn about a missing `templates/` web view folder. The email templates live in `templates/email/`.
- `application.yml` under `app.mail`:
  ```yaml
  site-name: ${MAIL_SITE_NAME:OET Practice}
  support-email: ${MAIL_SUPPORT_EMAIL:support@oetpractice.com}
  website-url: ${MAIL_WEBSITE_URL:${app.frontend.base-url}}
  ```
- New `com.oet.config.MailProperties` record with `@ConfigurationProperties("app.mail")` (from, siteName, supportEmail, websiteUrl), enabled via `@ConfigurationPropertiesScan` or `@EnableConfigurationProperties`.

### 2. Get card_no
- Add `@JsonProperty("card_no") String cardNumber` to `SslCommerzValidationResponse`. Fix any positional constructor calls in tests (`grep -rn "new SslCommerzValidationResponse" src/test`).
- Do **not** store it. It only goes into the event.

### 3. Event (snapshot taken inside the transaction)
New `com.oet.payment.event.PurchaseCompletedEvent` record:
```java
public record PurchaseCompletedEvent(
    String email, String firstName, String profession,
    String orderId, String packageName,
    LocalDateTime purchasedAt, LocalDateTime accessEndsAt,
    BigDecimal amount, String currency,
    String paymentMethod, String cardLast4) {}
```
Add a static helper `cardLast4(String maskedCardNo)` that returns the last 4 characters only if they match `\d{4}`, otherwise null.

### 4. Publish from `OrderValidationService`
- Inject `ApplicationEventPublisher eventPublisher`.
- In `markPaid`, inside the `VALID` block, after `recordPaymentOnUser(payment)`, add `eventPublisher.publishEvent(toPurchaseEvent(payment, validation))`. Read everything from `payment.getUser()` here, while the session is open.
- Keep `toPurchaseEvent` as a private method so `markPaid` stays under 30 lines.

### 5. Listener
New `com.oet.payment.event.PurchaseEmailListener`:
```java
@Async
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onPurchaseCompleted(PurchaseCompletedEvent event) {
    try { purchaseEmailService.sendPurchaseConfirmation(event); }
    catch (MailException | MessagingException e) {
        log.error("Purchase confirmation email failed: orderId={}", event.orderId(), e);
    }
}
```
- Sending only after commit means a rolled-back payment never triggers an email.
- An email failure must never affect the payment, so log it with the orderId only. Never log card data.

### 6. Email service
New `com.oet.payment.service.PurchaseEmailService`. A separate class keeps the auth `EmailService` small.
- Inject `JavaMailSender`, `SpringTemplateEngine` and `MailProperties`.
- Build a Thymeleaf `Context` from the event plus config (siteName, supportEmail, websiteUrl, loginUrl, formatted dates and amount).
- Render `email/purchase-confirmation.html` and `email/purchase-confirmation.txt` (use a text-mode template resolver, or a `TEXT` template in the same engine through a second `ClassLoaderTemplateResolver` with `TemplateMode.TEXT` and suffix `.txt`).
- Build a `MimeMessageHelper(mime, true, "UTF-8")` and call `setText(plainText, html)`.
- Subject: `Your OET Preparation Course is ready, {firstName}! (Order #{orderId})`.

### 7. Templates (`src/main/resources/templates/email/`)
- `purchase-confirmation.html`: table-based layout with inline CSS (for email-client compatibility), max width 600px. Sections follow the docx:
  - preheader "Thank you for your purchase. Here's how to start learning today."
  - greeting
  - thank-you paragraph
  - **Order Summary** table (Order number, Date of purchase, Package, Profession stream `th:if`, Access period, Amount paid, Payment method + `th:if` "ending in ####")
  - **How to Get Started**: login button/link to `loginUrl` plus the user's email
  - **Need Help?** with a `mailto:` support link
  - sign-off "Warm regards, {websiteUrl}"
  - grey footer "This is an automated message sent to {email} because you made a purchase on {siteName}. Please do not reply directly to this email."
  - Use only `th:text` (escaped), never `th:utext`.
- `purchase-confirmation.txt`: the same content as plain text.

### 8. Tests
No new tests, per the user's request. Only fix existing tests that stop compiling: add `mock(ApplicationEventPublisher.class)` to the hand-built `OrderValidationService` in `OrderValidationServiceTest.setUp()`, and add the new `card_no` argument to any positional `SslCommerzValidationResponse` constructor calls.

## Files
- Modified: `pom.xml`, `application.yml`, `payment/dto/SslCommerzValidationResponse.java`, `payment/service/OrderValidationService.java`, `OrderValidationServiceTest.java`
- New: `config/MailProperties.java` (+ Thymeleaf text resolver bean if needed in `config/MailTemplateConfig.java`), `payment/event/PurchaseCompletedEvent.java`, `payment/event/PurchaseEmailListener.java`, `payment/service/PurchaseEmailService.java`, `templates/email/purchase-confirmation.{html,txt}`.
- No DB migration needed.

## Verification
1. `./mvnw test`: the code compiles and the existing tests still pass.
2. Local run with MailHog/Mailpit (`SMTP_HOST=localhost SMTP_PORT=1025`, auth/starttls off in dev). Complete a sandbox SSLCommerz purchase and confirm that:
   - exactly one email arrives, even though both the redirect and the IPN fire
   - the HTML looks right and the text alternative is present
   - the order id and dates match the `payments` and `users` rows
3. Force a high-risk/ON_HOLD payment and confirm no email is sent.
4. Stop the SMTP server and confirm the payment still completes and an ERROR log appears.
