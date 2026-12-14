package ru.saschoolsport.user.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.saschoolsport.contracts.user.UserDto;
import ru.saschoolsport.user.dto.*;
import ru.saschoolsport.user.service.UserService;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/v1/users/{id}")
    public ResponseEntity<UserDto> getUserById(@PathVariable("id") UUID userId) {
        return ResponseEntity.ok(userService.getUserById(userId));
    }

    @GetMapping("/v1/users")
    public ResponseEntity<GetUsers.Response> getUsersList(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "updatedAt") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "desc") String sortDir) {
        var request = new GetUsers.Request(page, size, sortBy, sortDir);
        return ResponseEntity.ok(GetUsers.Response.from(userService.getUsers(request)));
    }

    @PutMapping("/v1/users/{id}")
    public ResponseEntity<Void> updateUser(
            @PathVariable("id") UUID userId,
            @Valid @RequestBody UpdateUser.Request request) {
        userService.updateUser(userId, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/v1/users/register")
    public ResponseEntity<Register.Response> register(@Valid @RequestBody Register.Request request) {
        log.info("Registering new user: {}", request.email());
        Register.Response body = Register.Response.fromEntity(userService.createUser(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/v1/me/balance/history")
    public ResponseEntity<GetBalanceHistory.Response> balanceHistory(
            @RequestHeader(value = "X-User-Id") String requestUserId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        var request = new GetBalanceHistory.Request(page, size);
        return ResponseEntity.ok(userService.getMyBalanceHistory(userId(requestUserId), request));
    }

    @GetMapping("/v1/me/profile")
    public ResponseEntity<UserProfileDto> profile(
            @RequestHeader(value = "X-User-Id") String requestUserId) {
        return ResponseEntity.ok(userService.getUserProfile(userId(requestUserId)));
    }

    @PutMapping("/v1/me/profile")
    public ResponseEntity<UserProfileDto> updateProfile(
            @RequestHeader(value = "X-User-Id") String requestUserId,
            @Valid @RequestBody UpdateProfile.Request request) {
        return ResponseEntity.ok(userService.updateMyProfile(userId(requestUserId), request));
    }

    private static UUID userId(String requestUserId) {
        if (requestUserId == null || requestUserId.isBlank()) {
            throw new IllegalArgumentException("Missing or empty X-User-Id header");
        }
        try {
            return UUID.fromString(requestUserId);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid X-User-Id format: " + requestUserId);
        }
    }

    @DeleteMapping("/v1/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable("id") UUID userId) {
        userService.deleteUser(userId);
        return ResponseEntity.noContent().build();
    }
}
