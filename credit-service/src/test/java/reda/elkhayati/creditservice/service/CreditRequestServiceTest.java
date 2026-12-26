package reda.elkhayati.creditservice.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reda.elkhayati.creditservice.domain.CreditRequestStatus;
import reda.elkhayati.creditservice.domain.SubmissionChannel;
import reda.elkhayati.creditservice.dto.AdvisorDashboardStatsDto;
import reda.elkhayati.creditservice.dto.CreateCreditRequestDto;
import reda.elkhayati.creditservice.dto.CreditRequestResponseDto;
import reda.elkhayati.creditservice.exception.BusinessRuleException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class CreditRequestServiceTest {

    @Autowired
    private CreditRequestService creditRequestService;

    @Autowired
    private TelegramLinkService telegramLinkService;

    @MockitoBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldSubmitCreditRequestAndPreventCrossCustomerAccess() {
        var dto = new CreateCreditRequestDto(new BigDecimal("20000.00"), 24);
        CreditRequestResponseDto created = creditRequestService.submitRequest(
                dto, "client-a", "Amina Bennani", SubmissionChannel.ANGULAR);

        assertNotNull(created.reference());
        assertTrue(created.reference().startsWith("CR-"));
        assertEquals(CreditRequestStatus.PENDING, created.status());

        assertThrows(AccessDeniedException.class, () ->
                creditRequestService.getByReferenceForCustomer(created.reference(), "client-b"));
    }

    @Test
    void shouldAcceptPendingRequestOnceAndPreventRepeatedDecision() {
        var dto = new CreateCreditRequestDto(new BigDecimal("50000.00"), 36);
        CreditRequestResponseDto created = creditRequestService.submitRequest(
                dto, "client-a", "Amina Bennani", SubmissionChannel.TELEGRAM);

        CreditRequestResponseDto accepted = creditRequestService.decideRequest(
                created.reference(), CreditRequestStatus.ACCEPTED, "Dossier complet", "advisor-1");
        assertEquals(CreditRequestStatus.ACCEPTED, accepted.status());
        assertEquals("Dossier complet", accepted.decisionReason());

        assertThrows(BusinessRuleException.class, () ->
                creditRequestService.decideRequest(
                        created.reference(), CreditRequestStatus.REJECTED, "Changement", "advisor-1"));
    }

    @Test
    void shouldEnforceSingleUseTelegramLinkingToken() {
        var tokenResp = telegramLinkService.generateLinkToken("client-tg-1", "Amina");
        assertNotNull(tokenResp.token());

        var link = telegramLinkService.verifyAndLink(tokenResp.token(), 999888777L);
        assertEquals("client-tg-1", link.getCustomerId());

        assertThrows(BusinessRuleException.class, () ->
                telegramLinkService.verifyAndLink(tokenResp.token(), 999888777L));
    }

    @Test
    void shouldComputeDashboardStats() {
        AdvisorDashboardStatsDto stats = creditRequestService.getDashboardStats(null, null);
        assertNotNull(stats);
        assertTrue(stats.pendingCount() >= 0);
    }
}
