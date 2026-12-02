package com.aniket.regdoc.validate;

import jakarta.validation.constraints.NotBlank;

/**
 * A simplified XEVMPD-style medicinal product record, as it would look just before submission.
 * The data used in this project is synthetic.
 */
public record ProductRecord(
        @NotBlank String productId,
        String productName,
        String activeSubstance,
        String strength,
        String pharmaceuticalForm,
        String routeOfAdministration,
        String authorisationNumber,
        String authorisationCountry,
        String mahName) {
}
