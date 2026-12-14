package ru.saschoolsport.user.mapper;

import ru.saschoolsport.contracts.user.UserDto;
import ru.saschoolsport.user.entity.User;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserDto fromEntity(User user) {
        return new UserDto(user.getId(), user.getFirstName(), user.getLastName(),
                user.getMiddleName(), user.getEmail(), user.getBirthDate());
    }
}
