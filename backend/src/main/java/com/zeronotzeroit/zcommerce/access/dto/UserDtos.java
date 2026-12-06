package com.zeronotzeroit.zcommerce.access.dto;

import com.zeronotzeroit.zcommerce.access.model.AccessUser;
import com.zeronotzeroit.zcommerce.access.model.Features;
import com.zeronotzeroit.zcommerce.authentication.StaffRole;
import jakarta.validation.constraints.*;
import java.util.Set;

public final class UserDtos {

    private UserDtos() {}

    public record User(
        String userId,
        String userCode,
        String username,
        String email,
        StaffRole role,
        boolean active
    ) {
        public static User from(AccessUser u) {
            return new User(u.getId(), u.code(), u.username(), u.email(), u.role(), u.getIsActive());
        }
    }

    public record Detail(User user, int revision, Set<String> permissions, Set<String> assignable) {
        public static Detail from(AccessUser u) {
            return new Detail(User.from(u), u.revision(), u.permissions(), Features.ceiling(u.role()));
        }
    }

    public record Create(
        @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9._-]{2,39}") String username,
        @NotBlank @Email @Size(max = 120) String email,
        @NotBlank @Size(min = 12, max = 180) String password,
        @NotNull StaffRole role,
        @NotNull @Size(max = 32) Set<@NotBlank @Size(max = 32) String> permissions
    ) {
        @Override
        public String toString() {
            return "Create[redacted]";
        }
    }

    public record Policy(
        @NotNull @PositiveOrZero Integer expectedRevision,
        @NotNull Boolean active,
        @NotNull @Size(max = 32) Set<@NotBlank @Size(max = 32) String> permissions
    ) {}

    public record RoleChange(@NotNull @PositiveOrZero Integer expectedRevision, @NotNull StaffRole role) {}

    public record EmailChange(@Email @NotBlank @Size(max = 120) String email) {}
}
