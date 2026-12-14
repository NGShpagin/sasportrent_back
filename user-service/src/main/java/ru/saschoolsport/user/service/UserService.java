package ru.saschoolsport.user.service;

import feign.FeignException;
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
import ru.saschoolsport.contracts.cart.CreateCart;
import ru.saschoolsport.contracts.order.GetOrderNumbers;
import ru.saschoolsport.contracts.user.AccruePoints;
import ru.saschoolsport.contracts.user.RestorePoints;
import ru.saschoolsport.contracts.user.SpendPoints;
import ru.saschoolsport.contracts.user.UserDto;
import ru.saschoolsport.user.client.AuthzServiceClient;
import ru.saschoolsport.user.client.CartServiceClient;
import ru.saschoolsport.user.client.OrderServiceClient;
import ru.saschoolsport.user.dto.*;
import ru.saschoolsport.user.entity.BalanceHistory;
import ru.saschoolsport.user.entity.BalanceTransactionType;
import ru.saschoolsport.user.entity.User;
import ru.saschoolsport.user.mapper.UserMapper;
import ru.saschoolsport.user.repository.BalanceHistoryRepository;
import ru.saschoolsport.user.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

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
    private final OrderServiceClient orderServiceClient;

    public GetBalanceHistory.Response getMyBalanceHistory(UUID userId, GetBalanceHistory.Request request) {
        int page = request.page();
        int size = request.size();
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        findActiveUserById(userId);
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt", "operationId"));
        Page<BalanceHistory> history = balanceHistoryRepository.findAllByUser_Id(userId, pageable);
        Set<UUID> orderIds = history.stream()
                .map(BalanceHistory::getOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return GetBalanceHistory.Response.from(history, orderNumbers(userId, orderIds));
    }

    private Map<UUID, String> orderNumbers(UUID userId, Set<UUID> orderIds) {
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        try {
            return orderServiceClient.getOrderNumbers(new GetOrderNumbers.Request(userId, orderIds)).numbers();
        } catch (FeignException e) {
            log.warn("Order numbers unavailable for balance history (status {})", e.status());
            return Map.of();
        }
    }

    @Transactional(readOnly = true)
    public UserProfileDto getUserProfile(UUID userId) {
        return UserProfileDto.fromEntity(findActiveUserById(userId));
    }

    @Transactional
    public UserProfileDto updateMyProfile(UUID userId, UpdateProfile.Request request) {
        User user = findActiveUserById(userId);
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        String middleName = request.middleName();
        user.setMiddleName(middleName == null || middleName.isBlank() ? null : middleName.trim());
        user.setSex(request.sex());
        user.setBirthDate(request.birthDate());
        return UserProfileDto.fromEntity(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(UUID id) {
        return UserMapper.fromEntity(findActiveUserById(id));
    }

    public Boolean checkUserExist(UUID userId) {
        return userRepository.existsById(userId);
    }

    @Transactional
    public SpendPoints.Response spendPoints(UUID userId, SpendPoints.Request request) {
        User user = userRepository.findActiveForUpdate(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        int balance = user.getCurrentBalancePoints() == null ? 0 : user.getCurrentBalancePoints();
        int used = Math.min(balance, request.maxPoints());
        if (used == 0) {
            return new SpendPoints.Response(0, balance);
        }
        int after = balance - used;
        user.setCurrentBalancePoints(after);
        balanceHistoryRepository.save(history(user, request.orderId(), -used, BalanceTransactionType.DEBIT, after));
        return new SpendPoints.Response(used, after);
    }

    @Transactional
    public AccruePoints.Response accruePoints(UUID userId, AccruePoints.Request request) {
        int points = request.amount()
                .multiply(BigDecimal.TEN)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .intValueExact();
        if (points == 0) {
            return new AccruePoints.Response(0);
        }
        User user = userRepository.findActiveForUpdate(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        int balance = user.getCurrentBalancePoints() == null ? 0 : user.getCurrentBalancePoints();
        int after = balance + points;
        user.setCurrentBalancePoints(after);
        balanceHistoryRepository.save(history(user, request.orderId(), points, BalanceTransactionType.CREDIT, after));
        return new AccruePoints.Response(points);
    }

    @Transactional
    public void restorePoints(UUID userId, RestorePoints.Request request) {
        User user = userRepository.findActiveForUpdate(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        int balance = user.getCurrentBalancePoints() == null ? 0 : user.getCurrentBalancePoints();
        int after = balance + request.points();
        user.setCurrentBalancePoints(after);
        balanceHistoryRepository.save(history(user, request.orderId(), request.points(), BalanceTransactionType.CREDIT, after));
    }

    @Transactional(readOnly = true)
    public UserDto getInternalUser(UUID userId, String email) {
        User user = userId != null
                ? userRepository.findByIdAndDeletedAtIsNull(userId).orElse(null)
                : userRepository.findByEmailAndDeletedAtIsNull(email).orElse(null);

        if (user == null) {
            throw new EntityNotFoundException("User not found");
        }
        return UserMapper.fromEntity(user);
    }

    @Transactional
    public User createUser(Register.Request request) {
        if (userRepository.existsByEmailAndDeletedAtIsNull(request.email())) {
            throw new EntityExistsException("Email already registered: " + request.email());
        }

        User user = new User();
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setMiddleName(request.middleName());
        user.setEmail(request.email());
        user.setSex(request.sex());
        user.setBirthDate(request.birthDate());
        user.setCurrentBalancePoints(WELCOME_BONUS_POINTS);

        User savedUser = userRepository.save(user);
        balanceHistoryRepository.save(history(
                savedUser, null, WELCOME_BONUS_POINTS, BalanceTransactionType.CREDIT, WELCOME_BONUS_POINTS));
        cartServiceClient.createUserCart(new CreateCart.Request(savedUser.getId()));
        authzServiceClient.assignRoleByCode(DEFAULT_USER_ROLE, savedUser.getId());
        return savedUser;
    }

    @Transactional
    public void updateUser(UUID id, UpdateUser.Request request) {
        User user = findActiveUserById(id);

        if (request.email() != null
                && !request.email().equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailAndDeletedAtIsNull(request.email())) {
            throw new EntityExistsException("Email already in use: " + request.email());
        }

        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setMiddleName(request.middleName());
        user.setEmail(request.email());
        user.setBirthDate(request.birthDate());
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
    public Page<User> getUsers(GetUsers.Request request) {
        int page = request.page();
        int size = request.size();
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }

        Sort.Direction direction = Sort.Direction.fromOptionalString(request.sortDir())
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));

        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(direction, resolveSortProperty(request.sortBy()), "id"));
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
