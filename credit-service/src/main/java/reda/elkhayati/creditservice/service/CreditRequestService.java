package reda.elkhayati.creditservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reda.elkhayati.creditservice.domain.CreditRequest;
import reda.elkhayati.creditservice.domain.CreditRequestStatus;
import reda.elkhayati.creditservice.domain.SubmissionChannel;
import reda.elkhayati.creditservice.dto.*;
import reda.elkhayati.creditservice.exception.BusinessRuleException;
import reda.elkhayati.creditservice.exception.ResourceNotFoundException;
import reda.elkhayati.creditservice.repository.CreditRequestRepository;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreditRequestService {

    private static final String REF_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Instant NO_LOWER_BOUND = Instant.EPOCH;
    private static final Instant NO_UPPER_BOUND = Instant.parse("9999-12-31T00:00:00Z");

    private final CreditRequestRepository creditRequestRepository;
    private final OutboxService outboxService;

    @Transactional
    public CreditRequestResponseDto submitRequest(
            CreateCreditRequestDto dto,
            String customerId,
            String customerName,
            SubmissionChannel channel) {

        String reference = generateUniqueReference();
        Instant now = Instant.now();

        CreditRequest entity = CreditRequest.builder()
                .reference(reference)
                .customerId(customerId)
                .customerName(customerName)
                .amount(dto.amount())
                .durationMonths(dto.durationMonths())
                .status(CreditRequestStatus.PENDING)
                .channel(channel)
                .submittedAt(now)
                .build();

        CreditRequest saved = creditRequestRepository.save(entity);

        outboxService.enqueueEvent(new CreditEventPayload(
                UUID.randomUUID().toString(),
                "CREDIT_REQUEST_CREATED",
                saved.getReference(),
                saved.getCustomerId(),
                saved.getChannel(),
                now,
                saved.getAmount(),
                saved.getDurationMonths(),
                saved.getStatus(),
                null,
                null
        ));

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<CreditRequestResponseDto> getCustomerRequests(String customerId) {
        return creditRequestRepository.findByCustomerIdOrderBySubmittedAtDesc(customerId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CreditRequestResponseDto getByReferenceForCustomer(String reference, String customerId) {
        CreditRequest request = creditRequestRepository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de crédit introuvable : " + reference));
        if (!request.getCustomerId().equals(customerId)) {
            throw new AccessDeniedException("Vous n'êtes pas autorisé à consulter cette demande.");
        }
        return toDto(request);
    }

    @Transactional(readOnly = true)
    public CreditRequestResponseDto getByReferenceForAdvisor(String reference) {
        CreditRequest request = creditRequestRepository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de crédit introuvable : " + reference));
        return toDto(request);
    }

    @Transactional(readOnly = true)
    public List<CreditRequestResponseDto> getAllForAdvisor(Instant from, Instant to, CreditRequestStatus status) {
        return findFiltered(from, to, status)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public CreditRequestResponseDto decideRequest(
            String reference,
            CreditRequestStatus decision,
            String reason,
            String advisorId) {

        if (decision != CreditRequestStatus.ACCEPTED && decision != CreditRequestStatus.REJECTED) {
            throw new BusinessRuleException("Décision invalide : doit être ACCEPTED ou REJECTED.");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Le motif de décision est obligatoire.");
        }

        CreditRequest request = creditRequestRepository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de crédit introuvable : " + reference));

        if (request.getStatus() != CreditRequestStatus.PENDING) {
            throw new BusinessRuleException("Cette demande a déjà été traitée (" + request.getStatus() + ").");
        }

        Instant now = Instant.now();
        request.setStatus(decision);
        request.setDecisionReason(reason.trim());
        request.setAdvisorId(advisorId);
        request.setDecidedAt(now);

        CreditRequest saved = creditRequestRepository.save(request);

        outboxService.enqueueEvent(new CreditEventPayload(
                UUID.randomUUID().toString(),
                "CREDIT_REQUEST_DECIDED",
                saved.getReference(),
                saved.getCustomerId(),
                saved.getChannel(),
                now,
                saved.getAmount(),
                saved.getDurationMonths(),
                saved.getStatus(),
                saved.getDecisionReason(),
                saved.getAdvisorId()
        ));

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public AdvisorDashboardStatsDto getDashboardStats(Instant from, Instant to) {
        List<CreditRequest> requests = findFiltered(from, to, null);

        long pending = requests.stream().filter(r -> r.getStatus() == CreditRequestStatus.PENDING).count();
        long accepted = requests.stream().filter(r -> r.getStatus() == CreditRequestStatus.ACCEPTED).count();
        long rejected = requests.stream().filter(r -> r.getStatus() == CreditRequestStatus.REJECTED).count();

        double avgHours = requests.stream()
                .filter(r -> r.getStatus() != CreditRequestStatus.PENDING && r.getDecidedAt() != null)
                .mapToDouble(r -> Duration.between(r.getSubmittedAt(), r.getDecidedAt()).toSeconds() / 3600.0)
                .average()
                .orElse(0.0);

        return new AdvisorDashboardStatsDto(pending, accepted, rejected, Math.round(avgHours * 100.0) / 100.0);
    }

    /**
     * PostgreSQL ne peut pas typer un paramètre de date nul ("? IS NULL") :
     * une borne absente est donc remplacée par une date extrême.
     */
    private List<CreditRequest> findFiltered(Instant from, Instant to, CreditRequestStatus status) {
        return creditRequestRepository.findFiltered(
                from != null ? from : NO_LOWER_BOUND,
                to != null ? to : NO_UPPER_BOUND,
                status);
    }

    private String generateUniqueReference() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("CR-");
            for (int i = 0; i < 6; i++) {
                sb.append(REF_CHARS.charAt(RANDOM.nextInt(REF_CHARS.length())));
            }
            String ref = sb.toString();
            if (creditRequestRepository.findByReference(ref).isEmpty()) {
                return ref;
            }
        }
        return "CR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private CreditRequestResponseDto toDto(CreditRequest r) {
        return new CreditRequestResponseDto(
                r.getId(),
                r.getReference(),
                r.getCustomerId(),
                r.getCustomerName(),
                r.getAmount(),
                r.getDurationMonths(),
                r.getStatus(),
                r.getChannel(),
                r.getSubmittedAt(),
                r.getDecidedAt(),
                r.getDecisionReason(),
                r.getAdvisorId()
        );
    }
}
