package ru.saschoolsport.user.dto;

import lombok.Builder;
import ru.saschoolsport.user.entity.User;

import java.util.UUID;

@Builder
public record UserContactInfoDto(
        UUID id,
        String firstName,
        String lastName,
        String email) {

    public static UserContactInfoDto fromEntity(User user) {
        return UserContactInfoDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .build();
    }
}
