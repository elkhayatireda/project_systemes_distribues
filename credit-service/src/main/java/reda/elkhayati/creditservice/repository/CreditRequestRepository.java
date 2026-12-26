package reda.elkhayati.creditservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import reda.elkhayati.creditservice.domain.CreditRequest;
import reda.elkhayati.creditservice.domain.CreditRequestStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    Optional<CreditRequest> findByReference(String reference);

    List<CreditRequest> findByCustomerIdOrderBySubmittedAtDesc(String customerId);

    List<CreditRequest> findAllByOrderBySubmittedAtDesc();

    @Query("SELECT c FROM CreditRequest c WHERE " +
           "(:from IS NULL OR c.submittedAt >= :from) AND " +
           "(:to IS NULL OR c.submittedAt <= :to) AND " +
           "(:status IS NULL OR c.status = :status) " +
           "ORDER BY c.submittedAt DESC")
    List<CreditRequest> findFiltered(
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("status") CreditRequestStatus status);
}
