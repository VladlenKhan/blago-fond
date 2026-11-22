package ru.mirea.fund.web.dto;

import jakarta.validation.constraints.*;
import ru.mirea.fund.web.domain.Role;
import ru.mirea.fund.web.domain.UserAccount;

import java.util.Set;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record Login(@NotBlank @Email @Size(max = 100) String email,
                        @NotBlank @Size(max = 72) String password) {}
    public record Refresh(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String refreshToken) {}
    public record PasswordChange(@NotBlank @Size(max = 72) String currentPassword,
                                 @NotBlank @Size(min = 12, max = 72) String newPassword) {}
    public record Tokens(String accessToken, String refreshToken, long expiresIn, User user) {}
    public record User(UUID id, String email, String name, Set<Role> roles, boolean active, boolean mustChangePassword) {
        public static User from(UserAccount account) {
            return new User(account.getId(), account.getEmail(), account.getName(), account.getRoles(),
                    account.isActive(), account.isMustChangePassword());
        }
    }
    public record UserInput(@NotBlank @Email @Size(max = 100) String email,
                            @NotBlank @Size(min = 2, max = 100) String name,
                            @NotEmpty Set<@NotNull Role> roles,
                            @NotNull Boolean active) {}
    public record ProvisionedUser(User user, String temporaryPassword) {}
}
