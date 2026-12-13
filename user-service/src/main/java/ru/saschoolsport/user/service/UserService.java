package ru.saschoolsport.user.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.user.client.AuthzServiceClient;
import ru.saschoolsport.user.client.CartServiceClient;
import ru.saschoolsport.user.dto.*;
import ru.saschoolsport.user.entity.BalanceHistory;
import ru.saschoolsport.user.entity.BalanceTransactionType;
import ru.saschoolsport.user.entity.User;
import ru.saschoolsport.user.repository.BalanceHistoryRepository;
import ru.saschoolsport.user.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private static final String DEFAULT_USER_ROLE = "ROLE_USER";
    private static final int WELCOME_BONUS_POINTS = 300;

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "email", "firstName", "lastName", "middleName", "createdAt", "updatedAt"
    );

    private final UserRepository userRepository;
    private final BalanceHistoryRepository balanceHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final CartServiceClient cartServiceClient;
    private final AuthzServiceClient authzServiceClient;

    @Transactional(readOnly = true)
    public GetBalanceHistoryResponse getMyBalanceHistory(UUID userId, int page, int size) {
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        findActiveUserById(userId);
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return GetBalanceHistoryResponse.from(balanceHistoryRepository.findAllByUser_Id(userId, pageable));
    }

    @Transactional(readOnly = true)
    public UserProfileDto getUserProfile(UUID userId) {
        return UserProfileDto.fromEntity(findActiveUserById(userId));
    }

    @Transactional
    public UserProfileDto updateMyProfile(UUID userId, UpdateProfileRequest request) {
        User user = findActiveUserById(userId);
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        String middleName = request.getMiddleName();
        user.setMiddleName(middleName == null || middleName.isBlank() ? null : middleName.trim());
        user.setSex(request.getSex());
        user.setBirthDate(request.getBirthDate());
        return UserProfileDto.fromEntity(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(UUID id) {
        return UserDto.fromEntity(findActiveUserById(id));
    }

    public Boolean checkUserExist(UUID userId) {
        return userRepository.existsById(userId);
    }

    @Transactional
    public SpendPointsResponse spendPoints(UUID userId, SpendPointsRequest request) {
        User user = userRepository.findActiveForUpdate(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        int balance = user.getCurrentBalancePoints() == null ? 0 : user.getCurrentBalancePoints();
        int used = Math.min(balance, request.getMaxPoints());
        if (used == 0) {
            return new SpendPointsResponse(0, balance);
        }
        int after = balance - used;
        user.setCurrentBalancePoints(after);
        balanceHistoryRepository.save(history(user, request.getOrderId(), -used, BalanceTransactionType.DEBIT, after));
        return new SpendPointsResponse(used, after);
    }

    @Transactional
    public AccruePointsResponse accruePoints(UUID userId, AccruePointsRequest request) {
        int points = request.getAmount()
                .multiply(BigDecimal.TEN)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .intValueExact();
        if (points == 0) {
            return new AccruePointsResponse(0);
        }
        User user = userRepository.findActiveForUpdate(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        int balance = user.getCurrentBalancePoints() == null ? 0 : user.getCurrentBalancePoints();
        int after = balance + points;
        user.setCurrentBalancePoints(after);
        balanceHistoryRepository.save(history(user, request.getOrderId(), points, BalanceTransactionType.CREDIT, after));
        return new AccruePointsResponse(points);
    }

    @Transactional
    public void restorePoints(UUID userId, RestorePointsRequest request) {
        User user = userRepository.findActiveForUpdate(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        int balance = user.getCurrentBalancePoints() == null ? 0 : user.getCurrentBalancePoints();
        int after = balance + request.getPoints();
        user.setCurrentBalancePoints(after);
        balanceHistoryRepository.save(history(user, request.getOrderId(), request.getPoints(), BalanceTransactionType.CREDIT, after));
    }

    @Transactional(readOnly = true)
    public UserDto getInternalUser(UUID userId, String email) {
        User user = userId != null
                ? userRepository.findByIdAndDeletedAtIsNull(userId).orElse(null)
                : userRepository.findByEmailAndDeletedAtIsNull(email).orElse(null);

        if (user == null) {
            throw new EntityNotFoundException("User not found");
        }
        return UserDto.fromEntity(user);
    }

    @Transactional
    public User createUser(RegisterRequest request) {
        if (userRepository.existsByEmailAndDeletedAtIsNull(request.getEmail())) {
            throw new EntityExistsException("Email already registered: " + request.getEmail());
        }

        User user = new User();
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setMiddleName(request.getMiddleName());
        user.setEmail(request.getEmail());
        user.setSex(request.getSex());
        user.setBirthDate(request.getBirthDate());
        user.setCurrentBalancePoints(WELCOME_BONUS_POINTS);

        User savedUser = userRepository.save(user);
        balanceHistoryRepository.save(history(
                savedUser, null, WELCOME_BONUS_POINTS, BalanceTransactionType.CREDIT, WELCOME_BONUS_POINTS));
        cartServiceClient.createUserCart(new InternalCreateUserCartRequest(savedUser.getId()));
        authzServiceClient.assignRoleByCode(DEFAULT_USER_ROLE, savedUser.getId());
        return savedUser;
    }

    @Transactional
    public void updateUser(UUID id, UpdateUserRequest request) {
        User user = findActiveUserById(id);

        if (request.getEmail() != null
                && !request.getEmail().equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailAndDeletedAtIsNull(request.getEmail())) {
            throw new EntityExistsException("Email already in use: " + request.getEmail());
        }

        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setMiddleName(request.getMiddleName());
        user.setEmail(request.getEmail());
        user.setBirthDate(request.getBirthDate());
        User savedUser = userRepository.save(user);
    }

    @Transactional
    public void deleteUser(UUID id) {
        User user = findActiveUserById(id);
        user.setDeletedAt(Instant.now());
        User savedUser = userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public List<UserContactInfoDto> getUserContactInfo(List<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return userRepository.findAllByIdInAndDeletedAtIsNull(userIds).stream()
                .map(UserContactInfoDto::fromEntity)
                .toList();
    }

    public boolean checkPassword(User user, String rawPassword) {
        return passwordEncoder.matches(rawPassword, user.getPasswordHash());
    }

    @Transactional(readOnly = true)
    public Page<User> getUsers(int page, int size, String sortBy, String sortDir) {
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }

        Sort.Direction direction = Sort.Direction.fromOptionalString(sortDir)
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));

        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(direction, resolveSortProperty(sortBy)));
        return userRepository.findAllByDeletedAtIsNull(pageable);
    }

    @Transactional(readOnly = true)
    public User validateCredentials(String email, String password) {
        User user = userRepository.findByEmailAndDeletedAtIsNull(email)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        if (!checkPassword(user, password)) {
            throw new IllegalArgumentException("Invalid password");
        }
        return user;
    }

    private static BalanceHistory history(
            User user,
            UUID orderId,
            int change,
            BalanceTransactionType type,
            int balanceAfter) {
        BalanceHistory history = new BalanceHistory();
        history.setUser(user);
        history.setOrderId(orderId);
        history.setChangeBalancePoints(change);
        history.setType(type);
        history.setBalanceAfter(balanceAfter);
        return history;
    }

    public User findActiveUserById(UUID id) {
        return userRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + id));
    }

    private Pageable sanitizePageable(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sanitizeSort(pageable.getSort()));
    }

    private String resolveSortProperty(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "email";
        }
        if (ALLOWED_SORT_PROPERTIES.contains(sortBy)) {
            return sortBy;
        }
        String camelCase = toCamelCase(sortBy);
        if (ALLOWED_SORT_PROPERTIES.contains(camelCase)) {
            return camelCase;
        }
        throw new IllegalArgumentException(
                "Invalid sort property: " + sortBy + ". Allowed: " + ALLOWED_SORT_PROPERTIES);
    }

    private static String toCamelCase(String snakeCase) {
        if (!snakeCase.contains("_")) {
            return snakeCase;
        }
        StringBuilder result = new StringBuilder();
        boolean upperNext = false;
        for (char ch : snakeCase.toCharArray()) {
            if (ch == '_') {
                upperNext = true;
            } else if (upperNext) {
                result.append(Character.toUpperCase(ch));
                upperNext = false;
            } else {
                result.append(ch);
            }
        }
        return result.toString();
    }

    private Sort sanitizeSort(Sort sort) {
        if (sort.isUnsorted()) {
            return Sort.by(Sort.Direction.ASC, "email");
        }
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_PROPERTIES.contains(order.getProperty())) {
                throw new IllegalArgumentException(
                        "Invalid sort property: " + order.getProperty()
                                + ". Allowed: " + ALLOWED_SORT_PROPERTIES);
            }
        }
        return sort;
    }
}
