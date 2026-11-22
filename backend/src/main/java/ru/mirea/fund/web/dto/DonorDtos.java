package ru.mirea.fund.web.dto;

import jakarta.validation.constraints.*;
import ru.mirea.fund.web.domain.Donor;

import java.time.LocalDate;

public final class DonorDtos {
    private DonorDtos() {}

    public record Input(@NotBlank @Size(min = 3, max = 100) String fullName,
                        @NotBlank @Email @Size(max = 100) String email,
                        @NotBlank @Pattern(regexp = "[+0-9][0-9\\s()+-]{4,19}") String phone,
                        @NotBlank @Size(max = 50) String city, @NotNull Boolean active) {}

    public record View(int id, String fullName, String email, String phone, String city,
                       LocalDate registeredAt, boolean active) {
        public static View from(Donor donor) {
            return new View(donor.getId(), donor.getFullName(), donor.getEmail(), donor.getPhone(),
                    donor.getCity(), donor.getRegisteredAt(), donor.isActive());
        }
    }
}
