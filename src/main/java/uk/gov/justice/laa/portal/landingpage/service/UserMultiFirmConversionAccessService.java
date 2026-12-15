package uk.gov.justice.laa.portal.landingpage.service;

import org.springframework.stereotype.Service;
import org.springframework.security.core.context.SecurityContextHolder;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserPermissions;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class UserMultiFirmConversionAccessService {

    private final AccessControlService accessControlService;
    private final UserProfileQueryService userProfileQueryService;
    private final DataApiFeatureFlagService featureFlags;

    public UserMultiFirmConversionAccessService(AccessControlService accessControlService,
                                                UserProfileQueryService userProfileQueryService,
                                                DataApiFeatureFlagService featureFlags) {
        this.accessControlService = accessControlService;
        this.userProfileQueryService = userProfileQueryService;
        this.featureFlags = featureFlags;
    }

    public boolean canConvert(String profileId) {
        if (!featureFlags.isConvertUserToMultiFirmDataApiEnabled()) {
            return accessControlService.authenticatedUserHasPermission(Permission.EDIT_EXTERNAL_USER)
                    && accessControlService.canEditUser(profileId)
                    && accessControlService.authenticatedUserIsInternal()
                    && accessControlService.authenticatedUserHasPermission(Permission.CONVERT_USER_TO_MULTI_FIRM);
        }

        UUID targetProfileId;
        try {
            targetProfileId = UUID.fromString(profileId);
        } catch (IllegalArgumentException exception) {
            return false;
        }

        return canConvertApiProfile(() -> userProfileQueryService.getMultiFirmConversionProfile(targetProfileId));
    }

    /** Checks access using a target profile already fetched for the manage-user page. */
    public boolean canConvertProfile(UserProfileDetailView target) {
        if (!featureFlags.isConvertUserToMultiFirmDataApiEnabled()) {
            return canConvert(target.userProfileId().toString());
        }
        return canConvertApiProfile(() -> target);
    }

    private boolean canConvertApiProfile(Supplier<UserProfileDetailView> targetProfile) {
        CurrentUserPermissions permissions = CurrentUserPermissionsService
                .cachedPermissions(SecurityContextHolder.getContext().getAuthentication()).orElse(null);
        if (permissions == null || !permissions.allows(Permission.EDIT_EXTERNAL_USER)
                || !permissions.allows(Permission.CONVERT_USER_TO_MULTI_FIRM)) {
            return false;
        }

        var actor = userProfileQueryService.getCurrentProfile();
        var target = targetProfile.get();
        boolean actorIsInternal = actor.userType() == uk.gov.justice.laa.datauserapi.contracts.domain.UserType.INTERNAL;
        boolean targetIsExternal = target.userType() == uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL;
        boolean sameFirm = actor.firmId() != null && Objects.equals(actor.firmId(), target.firmId());
        boolean canEditTarget = actorIsInternal || sameFirm;
        return actor.activeProfile() && actorIsInternal && targetIsExternal && canEditTarget;
    }
}
