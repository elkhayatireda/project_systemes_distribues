package reda.elkhayati.creditservice.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateCreditRequestDto(
        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "1000.00", message = "Le montant minimum est de 1 000 MAD")
        @DecimalMax(value = "10000000.00", message = "Le montant maximum est de 10 000 000 MAD")
        BigDecimal amount,

        @NotNull(message = "La durée est obligatoire")
        @Min(value = 3, message = "La durée minimum est de 3 mois")
        @Max(value = 360, message = "La durée maximum est de 360 mois")
        Integer durationMonths
) {}
