package database.projectx.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import database.projectx.dto.UserResponse;
import database.projectx.exception.BadRequestException;
import database.projectx.exception.DuplicateResourceException;
import database.projectx.exception.BadRequestException;
import database.projectx.exception.DuplicateResourceException;
import database.projectx.model.User;
import database.projectx.model.UserEmails;
import database.projectx.repository.UserEmailsRepository;
import database.projectx.repository.UserRepository;
import database.projectx.repository.VerificationTokenRepository;
import database.projectx.security.CustomUserDetails;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String FRONTEND_URL = "http://localhost:5173";

    private static final String FRONTEND_URL = "http://localhost:5173";

    @Mock private UserRepository userRepository;
    @Mock private UserEmailsRepository userEmailsRepository;
    @Mock private EmailVerificationService emailVerificationService;
    @Mock private EmailService emailService;

    @InjectMocks private UserService userService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(userService, "frontendUrl", FRONTEND_URL);
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(userService, "frontendUrl", FRONTEND_URL);
    }

    @Test
    void getAllUsers_shouldReturnAllUsers() {
        User alice = user();
        User bob = new User(); bob.setId(2L); bob.setDisplayName("bob");
        when(userRepository.findAll()).thenReturn(List.of(alice, bob));

        List<User> result = userService.getAllUsers();

        assertThat(result).extracting(User::getDisplayName).containsExactly("alice", "bob");
    }

    @Test
    void createUser_shouldSaveAndReturnUser() {
        User user = user();
        when(userRepository.save(user)).thenReturn(user);

        User result = userService.createUser(user);

        assertThat(result).isSameAs(user);
    }

    @Test
    void getMe_whenAuthenticated_shouldReturnProfile() {
        User user = user();
        UserEmails email = email(user);
        CustomUserDetails principal = CustomUserDetails.from(user, "alice@test.com", "hash", true);

        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userEmailsRepository.findByEmail("alice@test.com")).thenReturn(Optional.of(email));

        UserResponse response = userService.getMe(authentication);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.displayName()).isEqualTo("alice");
        assertThat(response.email()).isEqualTo("alice@test.com");
        assertThat(response.emailVerified()).isTrue();
    }

    @Test
    void getMe_whenUserMissing_shouldThrowException() {
        User user = user();
        CustomUserDetails principal = CustomUserDetails.from(user, "alice@test.com", "hash", true);

        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getMe(authentication))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("user not found");
    }

    @Test
    void getMe_whenEmailMissing_shouldThrowException() {
        User user = user();
        CustomUserDetails principal = CustomUserDetails.from(user, "alice@test.com", "hash", true);

        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userEmailsRepository.findByEmail("alice@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getMe(authentication))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("email not found");
    }

    // ---------------- attachEmail ----------------

    @Test
    void attachEmail_whenEmailAlreadyUsed_shouldThrowDuplicate() {
        when(userEmailsRepository.existsByEmail("taken@test.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.attachEmail(1L, "taken@test.com"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Этот email уже используется");

        verify(userEmailsRepository, never()).findByUserId(anyLong());
        verify(userEmailsRepository, never()).save(any());
        verifyNoInteractions(emailVerificationService, emailService);
    }

    @Test
    void attachEmail_whenAccountHasVerifiedEmail_shouldThrowBadRequest() {
        User user = user();
        UserEmails existing = email(user);

        when(userEmailsRepository.existsByEmail("new@test.com")).thenReturn(false);
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> userService.attachEmail(1L, "new@test.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("У вас уже есть подтвержденный email");

        assertThat(existing.getEmail()).isEqualTo("alice@test.com");
        verify(userEmailsRepository, never()).save(any());
        verifyNoInteractions(emailVerificationService, emailService);
    }

    @Test
    void attachEmail_whenExistingUnverifiedEmail_shouldReplaceIt() {
        User user = user();
        UserEmails existing = new UserEmails();
        existing.setId(10L);
        existing.setUser(user);
        existing.setEmail("old@test.com");
        existing.setIsVerified(false);

        when(userEmailsRepository.existsByEmail("new@test.com")).thenReturn(false);
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.of(existing));
        when(emailVerificationService.createVerificationToken(existing)).thenReturn("raw-token");

        userService.attachEmail(1L, "new@test.com");

        assertThat(existing.getEmail()).isEqualTo("new@test.com");
        assertThat(existing.getIsVerified()).isFalse();
        verify(userEmailsRepository).save(existing);
        verify(emailVerificationService).createVerificationToken(existing);
        verify(emailService).sendVerificationEmail(
                "new@test.com",
                FRONTEND_URL + "/verify?token=raw-token");
    }

    @Test
    void attachEmail_whenAccountHasNoEmail_shouldCreateEmailForUser() {
        User user = user();

        when(userEmailsRepository.existsByEmail("new@test.com")).thenReturn(false);
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(1L)).thenReturn(user);
        when(emailVerificationService.createVerificationToken(any(UserEmails.class))).thenReturn("raw-token");

        userService.attachEmail(1L, "new@test.com");

        ArgumentCaptor<UserEmails> captor = ArgumentCaptor.forClass(UserEmails.class);
        verify(userEmailsRepository).save(captor.capture());
        UserEmails saved = captor.getValue();

        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getEmail()).isEqualTo("new@test.com");
        assertThat(saved.getIsVerified()).isFalse();
        verify(emailVerificationService).createVerificationToken(saved);
        verify(emailService).sendVerificationEmail(
                "new@test.com",
                FRONTEND_URL + "/verify?token=raw-token");
    }

    private static User user() {
        User user = new User();
        user.setId(1L);
        user.setDisplayName("alice");
        return user;
    }

    private static UserEmails email(User user) {
        UserEmails email = new UserEmails();
        email.setEmail("alice@test.com");
        email.setUser(user);
        email.setIsVerified(true);
        return email;
    }
}
