package ru.saschoolsport.user.dto;

import ru.saschoolsport.user.entity.Sex;
import ru.saschoolsport.user.entity.User;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileDto {
    private UUID id;
    private String firstName;
    private String lastName;
    private String middleName;
    private String email;
    private Sex sex;
    private LocalDate birthDate;
    private Integer currentBalancePoints;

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
