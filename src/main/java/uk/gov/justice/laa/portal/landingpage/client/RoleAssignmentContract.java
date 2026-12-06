package uk.gov.justice.laa.portal.landingpage.client;

import java.util.List;
import java.util.UUID;

public final class RoleAssignmentContract {

    private RoleAssignmentContract() {
    }

    public record Role(UUID appRoleId, String name, Boolean assigned) {

        // The real data-api does not yet populate "assigned" on every response (e.g. the
        // assign-app-roles command result). Treat a missing/null field as "not assigned" instead
        // of failing deserialization, so the app keeps working until the data-api contract catches up.
        public Role {
            assigned = Boolean.TRUE.equals(assigned);
        }
    }

    public record Options(List<Role> items) { }

    public record Command(UUID userProfileId, List<UUID> appRoleIds) { }

    // NOTE: the assign-app-roles command does NOT echo back userProfileId/assignedRoles - it returns
    // the shared uk.gov.justice.laa.datauserapi.contracts.response.CommandResult{success, message}
    // shape, same as every other command endpoint (updateUserDetails, deleteUser, etc). A previous
    // "Result" record here assumed a role-echoing response that the real data-api never sent, which
    // caused assign-app-roles to always fail validation.
}
