package reda.elkhayati.creditservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reda.elkhayati.creditservice.domain.CreditRequestStatus;
import reda.elkhayati.creditservice.domain.SubmissionChannel;
import reda.elkhayati.creditservice.dto.AdvisorDashboardStatsDto;
import reda.elkhayati.creditservice.dto.CreateCreditRequestDto;
import reda.elkhayati.creditservice.dto.CreditRequestResponseDto;
import reda.elkhayati.creditservice.dto.DecisionRequestDto;
import reda.elkhayati.creditservice.service.CreditRequestService;

import java.time.Instant;
import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Credit Requests", description = "Endpoints for customers and advisors")
public class CreditController {

    private final CreditRequestService creditRequestService;

    @PostMapping("/api/credits")
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Submit a new credit request (Customer)")
    public ResponseEntity<CreditRequestResponseDto> submitRequest(
            @Valid @RequestBody CreateCreditRequestDto dto,
            @AuthenticationPrincipal Jwt jwt) {
        String customerId = jwt.getSubject();
        String customerName = extractCustomerName(jwt);
        CreditRequestResponseDto created = creditRequestService.submitRequest(
                dto, customerId, customerName, SubmissionChannel.ANGULAR);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/credits/my")
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Get authenticated customer's credit requests")
    public ResponseEntity<List<CreditRequestResponseDto>> getMyRequests(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(creditRequestService.getCustomerRequests(jwt.getSubject()));
    }

    @GetMapping("/api/credits/{reference}")
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Get a specific credit request by reference (Customer)")
    public ResponseEntity<CreditRequestResponseDto> getMyRequestByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(creditRequestService.getByReferenceForCustomer(reference, jwt.getSubject()));
    }

    @GetMapping("/api/advisor/credits")
    @PreAuthorize("hasRole('CONSEILLER')")
    @Operation(summary = "List all credit requests with optional filters (Advisor)")
    public ResponseEntity<List<CreditRequestResponseDto>> listAllForAdvisor(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) CreditRequestStatus status) {
        return ResponseEntity.ok(creditRequestService.getAllForAdvisor(from, to, status));
    }

    @GetMapping("/api/advisor/credits/{reference}")
    @PreAuthorize("hasRole('CONSEILLER')")
    @Operation(summary = "Get credit request details by reference (Advisor)")
    public ResponseEntity<CreditRequestResponseDto> getForAdvisor(@PathVariable String reference) {
        return ResponseEntity.ok(creditRequestService.getByReferenceForAdvisor(reference));
    }

    @PostMapping("/api/advisor/credits/{reference}/accept")
    @PreAuthorize("hasRole('CONSEILLER')")
    @Operation(summary = "Accept a pending credit request (Advisor)")
    public ResponseEntity<CreditRequestResponseDto> acceptRequest(
            @PathVariable String reference,
            @Valid @RequestBody DecisionRequestDto dto,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(creditRequestService.decideRequest(
                reference, CreditRequestStatus.ACCEPTED, dto.reason(), jwt.getSubject()));
    }

    @PostMapping("/api/advisor/credits/{reference}/reject")
    @PreAuthorize("hasRole('CONSEILLER')")
    @Operation(summary = "Reject a pending credit request (Advisor)")
    public ResponseEntity<CreditRequestResponseDto> rejectRequest(
            @PathVariable String reference,
            @Valid @RequestBody DecisionRequestDto dto,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(creditRequestService.decideRequest(
                reference, CreditRequestStatus.REJECTED, dto.reason(), jwt.getSubject()));
    }

    @GetMapping("/api/advisor/dashboard/stats")
    @PreAuthorize("hasRole('CONSEILLER')")
    @Operation(summary = "Get advisor dashboard KPIs (Advisor)")
    public ResponseEntity<AdvisorDashboardStatsDto> getDashboardStats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ResponseEntity.ok(creditRequestService.getDashboardStats(from, to));
    }

    private String extractCustomerName(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        if (name != null && !name.isBlank()) {
            return name;
        }
        String preferredUsername = jwt.getClaimAsString("preferred_username");
        return preferredUsername != null ? preferredUsername : jwt.getSubject();
    }
}
