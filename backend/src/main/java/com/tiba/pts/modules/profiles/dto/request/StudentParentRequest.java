package com.tiba.pts.modules.profiles.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tiba.pts.modules.profiles.domain.enums.ParentalLink;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record StudentParentRequest(
    @NotNull(message = "PARENTAL_LINK_REQUIRED") ParentalLink link,
    @JsonProperty("isLegalGuardian") boolean isLegalGuardian,
    Long existingParentId,
    @Valid ParentRequest parent) {

  @JsonIgnore
  @AssertTrue(message = "YOU_MUST_PROVIDE_EITHER_EXISTING_PARENT_ID_OR_NEW_PARENT_INFO")
  public boolean isParentDataProvided() {
    boolean hasExistingId = (existingParentId != null);
    boolean hasNewParent = (parent != null);
    return hasExistingId ^ hasNewParent;
  }
}
