package ru.saschoolsport.user.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.saschoolsport.user.client.AuthzServiceClient;
import ru.saschoolsport.user.client.CartServiceClient;
import ru.saschoolsport.user.dto.AccruePointsRequest;
import ru.saschoolsport.user.dto.AccruePointsResponse;
import ru.saschoolsport.user.dto.RegisterRequest;
import ru.saschoolsport.user.dto.UpdateProfileRequest;
import ru.saschoolsport.user.dto.UserProfileDto;
import ru.saschoolsport.user.entity.BalanceHistory;
import ru.saschoolsport.user.entity.BalanceTransactionType;
import ru.saschoolsport.user.entity.Sex;
import ru.saschoolsport.user.entity.User;
import ru.saschoolsport.user.repository.BalanceHistoryRepository;
import ru.saschoolsport.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceAccruePointsTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORDER_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    @Mock UserRepository userRepository;
    @Mock BalanceHistoryRepository balanceHistoryRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock CartServiceClient cartServiceClient;
    @Mock AuthzServiceClient authzServiceClient;

    UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(
                userRepository, balanceHistoryRepository, passwordEncoder, cartServiceClient, authzServiceClient);
    }

    @Test
    void updateMyProfile_savesNameSexAndBirthDate() {
        User user = new User();
        user.setId(USER_ID);
        user.setEmail("ann@example.com");
        user.setSex(Sex.male);
        user.setCurrentBalancePoints(4);
        when(userRepository.findByIdAndDeletedAtIsNull(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setFirstName("Анна");
        request.setLastName("Ли");
        request.setMiddleName("  ");
        request.setSex(Sex.female);
        request.setBirthDate(LocalDate.of(1992, 3, 4));

        UserProfileDto profile = service.updateMyProfile(USER_ID, request);

        assertThat(user.getFirstName()).isEqualTo("Анна");
        assertThat(user.getLastName()).isEqualTo("Ли");
        assertThat(user.getMiddleName()).isNull();
        assertThat(user.getSex()).isEqualTo(Sex.female);
        assertThat(user.getBirthDate()).isEqualTo(LocalDate.of(1992, 3, 4));
        assertThat(profile.getSex()).isEqualTo(Sex.female);
        assertThat(profile.getEmail()).isEqualTo("ann@example.com");
    }

    @Test
    void accruePoints_creditsTenPercentAndRecordsTheCredit() {
        User user = new User();
        user.setId(USER_ID);
        user.setCurrentBalancePoints(10);
        when(userRepository.findActiveForUpdate(USER_ID)).thenReturn(Optional.of(user));

        AccruePointsResponse response = service.accruePoints(USER_ID, new AccruePointsRequest(new BigDecimal("60.90"), ORDER_ID));

        assertThat(response.getAccruedPoints()).isEqualTo(6);
        assertThat(user.getCurrentBalancePoints()).isEqualTo(16);
        ArgumentCaptor<BalanceHistory> history = ArgumentCaptor.forClass(BalanceHistory.class);
        verify(balanceHistoryRepository).save(history.capture());
        assertThat(history.getValue().getChangeBalancePoints()).isEqualTo(6);
        assertThat(history.getValue().getType()).isEqualTo(BalanceTransactionType.CREDIT);
        assertThat(history.getValue().getOrderId()).isEqualTo(ORDER_ID);
        assertThat(history.getValue().getBalanceAfter()).isEqualTo(16);
    }

    @Test
    void createUser_creditsWelcomeBonusAndRecordsIt() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("new@example.com");
        request.setPassword("Secret1@");
        request.setFirstName("Ann");
        request.setLastName("Lee");
        request.setSex(Sex.female);
        when(userRepository.existsByEmailAndDeletedAtIsNull("new@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret1@")).thenReturn("hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(USER_ID);
            return user;
        });

        User saved = service.createUser(request);

        assertThat(saved.getCurrentBalancePoints()).isEqualTo(300);
        ArgumentCaptor<BalanceHistory> history = ArgumentCaptor.forClass(BalanceHistory.class);
        verify(balanceHistoryRepository).save(history.capture());
        assertThat(history.getValue().getUser()).isSameAs(saved);
        assertThat(history.getValue().getChangeBalancePoints()).isEqualTo(300);
        assertThat(history.getValue().getType()).isEqualTo(BalanceTransactionType.CREDIT);
        assertThat(history.getValue().getOrderId()).isNull();
        assertThat(history.getValue().getBalanceAfter()).isEqualTo(300);
    }

    @Test
    void accruePoints_doesNotRecordAZeroCredit() {
        AccruePointsResponse response = service.accruePoints(USER_ID, new AccruePointsRequest(new BigDecimal("4.99"), ORDER_ID));

        assertThat(response.getAccruedPoints()).isZero();
        verify(userRepository, never()).findActiveForUpdate(USER_ID);
        verify(balanceHistoryRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
