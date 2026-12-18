package uk.gov.justice.laa.portal.landingpage.forms;

import java.io.Serial;
import java.io.Serializable;

import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FirmSearchForm implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String firmSearch;

    /**
     * Identifier of the selected firm: an internal UUID (as a string) when backed by the local
     * database, or the firm code when backed by laa-data-user-api.
     */
    private String selectedFirmId;

    private boolean skipFirmSelection;

    public FirmSearchForm(String firmSearch, String selectedFirmId) {
        this.firmSearch = firmSearch;
        this.selectedFirmId = selectedFirmId;
    }

    public void setFirmSearch(String firmSearch) {
        if (firmSearch != null) {
            this.firmSearch = firmSearch.trim();
        }
    }

    @AssertTrue(message = "Please make a valid firm selection")
    public boolean isValid() {
        return skipFirmSelection ^ (firmSearch != null && !firmSearch.isBlank());
    }
}
