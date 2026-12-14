package ru.saschoolsport.user.controller;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ru.saschoolsport.user.dto.GetUsers;
import ru.saschoolsport.user.entity.User;
import ru.saschoolsport.user.exception.RestExceptionHandler;
import ru.saschoolsport.user.service.UserService;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    private static final UUID ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock UserService userService;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new UserController(userService), new InternalUserController(userService))
                .setControllerAdvice(new RestExceptionHandler())
                .build();
    }

    private static final String VALID_REGISTRATION = """
            {"email":"newuser@example.com","password":"Passw0rd@1","confirmPassword":"Passw0rd@1",
             "firstName":"Test","lastName":"User","sex":"male"}""";

    @Test
    void internalLookupOfUnknownUserIs404NotA500() throws Exception {
        // authz-service relies on this to tell "no such user" apart from "user-service is broken"
        when(userService.getInternalUser(ID, null)).thenThrow(new EntityNotFoundException("User not found"));

        mvc.perform(get("/v1/internal/users").param("userId", ID.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void internalLookupNeedsExactlyOneIdentifier() throws Exception {
        mvc.perform(get("/v1/internal/users")).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/internal/users").param("userId", ID.toString()).param("email", "x@example.com"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void userListPreservesQueryNamesDefaultsAndOneBasedPagination() throws Exception {
        User user = new User();
        user.setId(ID);
        var page = new PageImpl<>(List.of(user), PageRequest.of(0, 10), 1);
        when(userService.getUsers(new GetUsers.Request(1, 10, "updatedAt", "desc"))).thenReturn(page);
        when(userService.getUsers(new GetUsers.Request(1, 10, "email", "asc"))).thenReturn(page);

        mvc.perform(get("/v1/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.pagination.page").value(1))
                .andExpect(jsonPath("$.pagination.size").value(10))
                .andExpect(jsonPath("$.pagination.totalElements").value(1))
                .andExpect(jsonPath("$.pagination.totalPages").value(1));

        mvc.perform(get("/v1/users").param("sort_by", "email").param("sort_dir", "asc"))
                .andExpect(status().isOk());
    }

    @Test
    void getUnknownUserIs404() throws Exception {
        when(userService.getUserById(ID)).thenThrow(new EntityNotFoundException("User not found: " + ID));

        mvc.perform(get("/v1/users/" + ID)).andExpect(status().isNotFound());
    }

    @Test
    void registeringTakenEmailIs409NotA500() throws Exception {
        when(userService.createUser(any())).thenThrow(new EntityExistsException("Email already registered: newuser@example.com"));

        mvc.perform(post("/v1/users/register").contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email already registered: newuser@example.com"));
    }

    @Test
    void registerReturns201() throws Exception {
        User saved = new User();
        saved.setId(ID);
        saved.setEmail("newuser@example.com");
        when(userService.createUser(any())).thenReturn(saved);

        mvc.perform(post("/v1/users/register").contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()));
    }

    @Test
    void registerRejectsWeakPasswordAndMismatchWithAReadableMessage() throws Exception {
        mvc.perform(post("/v1/users/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"newuser@example.com\",\"password\":\"x\",\"confirmPassword\":\"x\","
                                + "\"firstName\":\"Test\",\"lastName\":\"User\",\"sex\":\"female\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));

        mvc.perform(post("/v1/users/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"newuser@example.com\",\"password\":\"Passw0rd@1\",\"confirmPassword\":\"Other0@pw\","
                                + "\"firstName\":\"Test\",\"lastName\":\"User\",\"sex\":\"male\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void credentialCheckNeverRevealsWhetherUserOrPasswordWasWrong() throws Exception {
        when(userService.validateCredentials("alice@example.com", "bad")).thenThrow(new IllegalArgumentException("Invalid password"));
        when(userService.validateCredentials("nobody@example.com", "x")).thenThrow(new EntityNotFoundException("User not found"));

        for (String body : new String[]{
                "{\"email\":\"alice@example.com\",\"password\":\"bad\"}", "{\"email\":\"nobody@example.com\",\"password\":\"x\"}"}) {
            mvc.perform(post("/v1/internal/auth/validate").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(""));
        }
    }
}
