package uk.gov.justice.laa.portal.landingpage.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import uk.gov.justice.laa.portal.landingpage.entity.FirmType;

@Slf4j
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class FirmDirectorySearchCriteria {

    // Nullable
    private String firmSearch;
    private String selectedFirmType;
    // Defaulted
    private String search = "";
    private int size = 10;
    private int page = 1;
    @NotNull
    @Pattern(regexp = "name|code|type")
    private String sort = "name";
    @NotNull
    @Pattern(regexp = "(?i:asc|desc)")
    private String direction = "asc";

    public void setSelectedFirmType(String selectedFirmType) {
        if (selectedFirmType == null || selectedFirmType.isEmpty()) {
            return;
        }
        this.selectedFirmType = String.valueOf(FirmType.valueOf(selectedFirmType));

    }
}
