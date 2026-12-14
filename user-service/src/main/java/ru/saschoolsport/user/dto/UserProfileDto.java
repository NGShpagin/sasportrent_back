package ru.saschoolsport.user.dto;

import lombok.Builder;
import ru.saschoolsport.user.entity.Sex;
import ru.saschoolsport.user.entity.User;

import java.time.LocalDate;
import java.util.UUID;

@Builder
public record UserProfileDto(
        UUID id,
        String firstName,
        String lastName,
        String middleName,
        String email,
        Sex sex,
        LocalDate birthDate,
        Integer currentBalancePoints) {

    public static UserProfileDto fromEntity(User user) {
        return UserProfileDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .middleName(user.getMiddleName())
                .email(user.getEmail())
                .sex(user.getSex())
                .birthDate(user.getBirthDate())
                .currentBalancePoints(user.getCurrentBalancePoints() == null ? 0 : user.getCurrentBalancePoints())
                .build();
    }
}
