package ru.saschoolsport.contracts.user;

import lombok.Builder;

import java.time.LocalDate;
import java.util.UUID;

@Builder
public record UserDto(
        UUID id,
        String firstName,
        String lastName,
        String middleName,
        String email,
        LocalDate birthDate) {
}
