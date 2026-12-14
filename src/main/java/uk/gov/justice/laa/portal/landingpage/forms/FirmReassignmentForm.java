package uk.gov.justice.laa.portal.landingpage.forms;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Form object for capturing firm reassignment details.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FirmReassignmentForm {

    @NotBlank(message = "Please select a firm")
    private String firmSearch;

    /**
     * Identifier of the selected firm: an internal UUID (as a string) when backed by the local
     * database, or the firm code when backed by laa-data-user-api.
     */
    @NotBlank(message = "Please select a firm")
    private String selectedFirmId;

    @NotBlank(message = "Please provide a reason for the reassignment")
    private String reason;
}
