package reda.elkhayati.creditservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DecisionRequestDto(
        @NotBlank(message = "Le motif de décision est obligatoire")
        @Size(min = 3, max = 500, message = "Le motif doit contenir entre 3 et 500 caractères")
        String reason
) {}
