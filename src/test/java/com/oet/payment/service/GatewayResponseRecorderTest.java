package com.oet.payment.service;

import com.oet.payment.client.SslCommerzSignatureVerifier;
import com.oet.payment.entity.GatewayEventType;
import com.oet.payment.entity.PaymentGatewayResponse;
import com.oet.payment.repository.PaymentGatewayResponseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GatewayResponseRecorderTest {

    @Mock
    private PaymentGatewayResponseRepository repository;
    @Mock
    private SslCommerzSignatureVerifier signatureVerifier;

    private GatewayResponseRecorder recorder;

    @BeforeEach
    void setUp() {
        recorder = new GatewayResponseRecorder(repository, new ObjectMapper(), signatureVerifier);
    }

    @Test
    void recordPayload_storesFormParamsAsJsonWithTransactionId() {
        when(signatureVerifier.isValid(any())).thenReturn(true);
        recorder.recordPayload(GatewayEventType.IPN, Map.of("tran_id", "OETABC123", "status", "VALID"));

        PaymentGatewayResponse saved = captureSaved();
        assertThat(saved.getEventType()).isEqualTo(GatewayEventType.IPN);
        assertThat(saved.getTransactionId()).isEqualTo("OETABC123");
        assertThat(saved.getPayload().get("status").asString()).isEqualTo("VALID");
    }

    @Test
    void recordPayload_hasNoRequestPayload() {
        when(signatureVerifier.isValid(any())).thenReturn(true);
        recorder.recordPayload(GatewayEventType.SUCCESS_CALLBACK, Map.of("tran_id", "OETABC123"));

        assertThat(captureSaved().getRequestPayload()).isNull();
    }

    @Test
    void recordPayload_unsignedPayload_isNotStored() {
        when(signatureVerifier.isValid(any())).thenReturn(false);

        recorder.recordPayload(GatewayEventType.FAIL_CALLBACK, Map.of("tran_id", "OETABC123", "junk", "x"));

        verifyNoInteractions(repository);
    }

    @Test
    void recordExchange_prefersTransactionIdFromResponse() {
        recorder.recordExchange(GatewayEventType.ORDER_VALIDATION, Map.of("val_id", "VAL1"),
                "{\"status\":\"VALID\",\"tran_id\":\"OETABC123\"}");

        PaymentGatewayResponse saved = captureSaved();
        assertThat(saved.getTransactionId()).isEqualTo("OETABC123");
        assertThat(saved.getRequestPayload().get("val_id").asString()).isEqualTo("VAL1");
    }

    @Test
    void recordExchange_usesRequestTransactionIdWhenResponseHasNone() {
        recorder.recordExchange(GatewayEventType.SESSION_CREATE, Map.of("tran_id", "OETABC123"),
                "{\"status\":\"SUCCESS\",\"sessionkey\":\"KEY\"}");

        PaymentGatewayResponse saved = captureSaved();
        assertThat(saved.getTransactionId()).isEqualTo("OETABC123");
        assertThat(saved.getPayload().get("sessionkey").asString()).isEqualTo("KEY");
    }

    @Test
    void recordExchange_stripsStoreCredentialsFromRequest() {
        recorder.recordExchange(GatewayEventType.SESSION_CREATE,
                Map.of("tran_id", "OETABC123", "store_id", "store", "store_passwd", "secret"), "{}");

        JsonNode request = captureSaved().getRequestPayload();
        assertThat(request.has("store_id")).isFalse();
        assertThat(request.has("store_passwd")).isFalse();
        assertThat(request.get("tran_id").asString()).isEqualTo("OETABC123");
    }

    @Test
    void recordExchange_keepsRequestWhenNoResponse() {
        recorder.recordExchange(GatewayEventType.SESSION_CREATE, Map.of("tran_id", "OETABC123"), null);

        PaymentGatewayResponse saved = captureSaved();
        assertThat(saved.getPayload()).isNull();
        assertThat(saved.getRequestPayload().get("tran_id").asString()).isEqualTo("OETABC123");
    }

    @Test
    void recordExchange_wrapsNonJsonResponse() {
        recorder.recordExchange(GatewayEventType.SESSION_QUERY, Map.of("sessionkey", "KEY"), "<html>error</html>");

        assertThat(captureSaved().getPayload().get("raw").asString()).isEqualTo("<html>error</html>");
    }

    @Test
    void recordPayload_truncatesOverlongTransactionId() {
        when(signatureVerifier.isValid(any())).thenReturn(true);
        recorder.recordPayload(GatewayEventType.FAIL_CALLBACK, Map.of("tran_id", "X".repeat(40)));

        assertThat(captureSaved().getTransactionId()).hasSize(30);
    }

    @Test
    void storageFailure_doesNotPropagate() {
        when(signatureVerifier.isValid(any())).thenReturn(true);
        when(repository.save(any())).thenThrow(new DataIntegrityViolationException("boom"));

        assertThatCode(() -> recorder.recordPayload(GatewayEventType.IPN, Map.of("tran_id", "OETABC123")))
                .doesNotThrowAnyException();
    }

    private PaymentGatewayResponse captureSaved() {
        ArgumentCaptor<PaymentGatewayResponse> captor = ArgumentCaptor.forClass(PaymentGatewayResponse.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }
}
