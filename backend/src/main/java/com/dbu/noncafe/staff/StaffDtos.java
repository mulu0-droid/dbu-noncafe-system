package com.dbu.noncafe.staff;

import com.dbu.noncafe.security.StaffPrincipal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class StaffDtos {
    private StaffDtos() {}

    public static final String USERNAME = "^[a-z0-9._-]{3,28}$";

    public record LoginRequest(@NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,28}$") String username,
                               @NotBlank @Size(max = 128) String password) {}

    public record VerifyRequest(@NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,28}$") String username,
                                @NotBlank @Pattern(regexp = "^[0-9]{4,9}$") String code) {}

    public record ChangePasswordRequest(@NotBlank @Size(max = 128) String currentPassword,
                                        @NotBlank @Size(max = 128) String newPassword) {}

    /** Answer to a correct password: a code was sent. (Wrong password = 401 INVALID_CREDENTIALS.) */
    public record MfaStarted(boolean mfaRequired, long expiresInSeconds, long resendAfterSeconds) {}

    public record StaffMe(String id, String username, String displayName, String role, boolean mustChangePassword) {
        public static StaffMe from(StaffPrincipal p) {
            return new StaffMe(p.id().toString(), p.username(), p.displayName(), p.role(), p.mustChangePassword());
        }
    }

    public record StaffRow(String id, String username, String displayName, String email, String role,
                           boolean enabled, boolean locked, Instant lastLoginAt) {}

    public record CreateStaffRequest(@NotBlank @Pattern(regexp = USERNAME) String username,
                                     @NotBlank @Size(max = 150) @jakarta.validation.constraints.Email String email,
                                     @NotBlank @Size(max = 100) String displayName,
                                     @NotBlank String role) {}

    public record UpdateStaffRequest(Boolean enabled, String role) {}

    /** The temporary password is shown ONCE, to the ICT admin, and the user must change it at first login. */
    public record StaffCreated(StaffRow staff, String temporaryPassword) {}

    public record DelegationRequest(@NotBlank String delegateId, @NotBlank @Size(min = 5, max = 300) String reason,
                                    @jakarta.validation.constraints.NotNull Instant validUntil) {}

    public record DelegationRow(String id, String delegateId, String delegateName, String reason, Instant validFrom,
                                Instant validUntil, boolean revoked, boolean active) {}

    static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            throw new com.dbu.noncafe.common.ApiException(com.dbu.noncafe.common.ErrorCode.NOT_FOUND);
        }
    }
}
