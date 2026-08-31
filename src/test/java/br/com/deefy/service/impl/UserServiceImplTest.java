package br.com.deefy.service.impl;

import br.com.deefy.dto.request.*;
import br.com.deefy.dto.response.UserResponseDTO;
import br.com.deefy.exception.EmailJaCadastradoException;
import br.com.deefy.exception.SenhaAtualIncorretaException;
import br.com.deefy.exception.TokenInvalidoException;
import br.com.deefy.exception.UsuarioNaoEncontradoException;
import br.com.deefy.mapper.UserMapper;
import br.com.deefy.model.Tipo;
import br.com.deefy.model.User;
import br.com.deefy.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.MockitoAnnotations;

import org.springframework.security.crypto.password.PasswordEncoder;
import br.com.deefy.security.JwtUtil;
import br.com.deefy.service.EmailService;
import br.com.deefy.service.ProfilePhotoStorageService;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// @ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private EmailService emailService;

    @Mock
    private ProfilePhotoStorageService profilePhotoStorageService;

    @InjectMocks
    private UserServiceImpl userService;

    private User user;
    private UserRequestDTO userRequest;
    private ActivateAccountRequestDTO activateRequest;
    private ForgotPasswordRequestDTO forgotPasswordRequest;
    private ResetPasswordRequestDTO resetPasswordRequest;
    private UpdateNameRequestDTO updateNameRequest;
    private UpdateProfilePhotoRequestDTO updateProfilePhotoRequest;
    private ChangePasswordRequestDTO changePasswordRequest;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        user = new User();
        user.setId(1L);
        user.setNome("Test User");
        user.setEmail("test@teste.com");
        user.setSenha("hashSenha");
        user.setTipoUsuario(Tipo.USER);
        user.setCreatedAt(LocalDateTime.now());

        userRequest = new UserRequestDTO("Test User", "test@teste.com", "123456");

        activateRequest = new ActivateAccountRequestDTO("valid-token");

        forgotPasswordRequest = new ForgotPasswordRequestDTO("test@teste.com");

        resetPasswordRequest = new ResetPasswordRequestDTO("valid-reset-token", "novaSenha123");

        updateNameRequest = new UpdateNameRequestDTO("Novo Nome");

        updateProfilePhotoRequest = new UpdateProfilePhotoRequestDTO("http://nova-foto.url");

        changePasswordRequest = new ChangePasswordRequestDTO("senhaAtual", "novaSenha");

        // Configure mocks with lenient mode
        lenient().when(userRepository.existsByEmail(anyString())).thenReturn(false);
        lenient().when(userRepository.findById(any())).thenReturn(Optional.empty());
        lenient().when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(user));
        lenient().when(jwtUtil.generateAccountActivationToken("Test User", "test@teste.com", "hashSenha")).thenReturn("token-123");
        lenient().when(jwtUtil.extractEmail("valid-token")).thenReturn("test@teste.com");
        lenient().when(jwtUtil.isAccountActivationTokenValid("valid-token")).thenReturn(true);
        lenient().when(jwtUtil.generatePasswordResetToken("test@teste.com")).thenReturn("reset-token-123");
        lenient().when(jwtUtil.isPasswordResetTokenValid("valid-reset-token")).thenReturn(true);
        lenient().when(jwtUtil.extractEmail("valid-reset-token")).thenReturn("test@teste.com");
    }

    @Test
    void createUser_Success() {
        when(userRepository.existsByEmail("test@teste.com")).thenReturn(false);

        UserResponseDTO result = userService.createUser(userRequest);

        assertNotNull(result);
        assertEquals("Test User", result.nome());
        assertEquals("test@teste.com", result.email());
        verify(userRepository).existsByEmail("test@teste.com");
        verify(emailService).enviarEmailAtivacaoConta("test@teste.com", "token-123");
    }

    @Test
    void createUser_EmailAlreadyExists_ThrowsException() {
        when(userRepository.existsByEmail("test@teste.com")).thenReturn(true);

        assertThrows(EmailJaCadastradoException.class,
                () -> userService.createUser(userRequest));
        verify(userRepository, never()).save(any());
    }

    @Test
    void activateAccount_ValidToken_Success() {
        when(userRepository.existsByEmail("test@teste.com")).thenReturn(false);

        assertDoesNotThrow(() -> userService.activateAccount(activateRequest));
        verify(userRepository).existsByEmail("test@teste.com");
    }

    @Test
    void activateAccount_InvalidToken_ThrowsException() {
        when(userRepository.existsByEmail("test@teste.com")).thenReturn(true);

        assertThrows(EmailJaCadastradoException.class,
                () -> userService.activateAccount(activateRequest));
        verify(userRepository, never()).save(any());
    }

    @Test
    void activateAccount_EmailAlreadyActivated_ThrowsException() {
        when(userRepository.existsByEmail("test@teste.com")).thenReturn(true);

        assertThrows(EmailJaCadastradoException.class,
                () -> userService.activateAccount(activateRequest));
    }

    @Test
    void findUserById_Success() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userMapper.toDTO(user)).thenReturn(new UserResponseDTO(1L, "Test User", "test@teste.com", null, LocalDateTime.now()));

        UserResponseDTO result = userService.findUserById(1L);

        assertNotNull(result);
        assertEquals(1L, result.id());
        assertEquals("Test User", result.nome());
        verify(userRepository).findById(1L);
    }

    @Test
    void findUserById_NotFound_ThrowsException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> userService.findUserById(99L));
    }

    @Test
    void findProfileByEmail_Success() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        when(userMapper.toDTO(user)).thenReturn(new UserResponseDTO(1L, "Test User", "test@teste.com", null, LocalDateTime.now()));

        UserResponseDTO result = userService.findProfileByEmail("test@teste.com");

        assertNotNull(result);
        assertEquals("Test User", result.nome());
        verify(userRepository).findByEmail("test@teste.com");
    }

    @Test
    void findProfileByEmail_NotFound_ThrowsException() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> userService.findProfileByEmail("test@teste.com"));
    }

    @Test
    void updateMyName_Success() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        when(userMapper.toDTO(user)).thenReturn(new UserResponseDTO(1L, "Novo Nome", "test@teste.com", null, LocalDateTime.now()));

        UserResponseDTO result = userService.updateMyName("test@teste.com", updateNameRequest);

        assertNotNull(result);
        assertEquals("Novo Nome", result.nome());
        verify(userRepository).findByEmail("test@teste.com");
        verify(userRepository).save(user);
    }

    @Test
    void updateMyName_NotFound_ThrowsException() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> userService.updateMyName("test@teste.com", updateNameRequest));
    }

    @Test
    void changeMyPassword_CurrentPasswordCorrect_Success() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("senhaAtual", user.getSenha())).thenReturn(true);

        assertDoesNotThrow(() -> userService.changeMyPassword("test@teste.com", changePasswordRequest));
        verify(userRepository).findByEmail("test@teste.com");
        verify(userRepository).save(user);
    }

    @Test
    void changeMyPassword_WrongCurrentPassword_ThrowsException() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("senhaErrada", user.getSenha())).thenReturn(false);

        assertThrows(SenhaAtualIncorretaException.class,
                () -> userService.changeMyPassword("test@teste.com", changePasswordRequest));
    }

    @Test
    void updateMyProfilePhoto_Success() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        MultipartFile mockFile = mock(MultipartFile.class);
        when(profilePhotoStorageService.uploadProfilePhoto(user, mockFile)).thenReturn("http://nova-foto.url");
        when(userMapper.toDTO(user)).thenReturn(new UserResponseDTO(1L, "Test User", "test@teste.com", "http://nova-foto.url", LocalDateTime.now()));

        UpdateProfilePhotoRequestDTO request = new UpdateProfilePhotoRequestDTO("http://antiga-foto.url");
        UserResponseDTO result = userService.updateMyProfilePhoto("test@teste.com", request);

        assertNotNull(result);
        assertEquals("http://nova-foto.url", result.fotoPerfilUrl());
        verify(userRepository).findByEmail("test@teste.com");
        verify(userRepository).save(user);
    }

    @Test
    void uploadMyProfilePhoto_Success() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        MultipartFile mockFile = mock(MultipartFile.class);
        when(profilePhotoStorageService.uploadProfilePhoto(user, mockFile)).thenReturn("http://storage.url/foto.jpg");
        when(userMapper.toDTO(user)).thenReturn(new UserResponseDTO(1L, "Test User", "test@teste.com", "http://storage.url/foto.jpg", LocalDateTime.now()));

        UserResponseDTO result = userService.uploadMyProfilePhoto("test@teste.com", mockFile);

        assertNotNull(result);
        assertEquals("http://storage.url/foto.jpg", result.fotoPerfilUrl());
        verify(userRepository).findByEmail("test@teste.com");
        verify(profilePhotoStorageService).uploadProfilePhoto(user, mockFile);
        verify(userRepository).save(user);
    }

    @Test
    void removeMyProfilePhoto_Success() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        when(userMapper.toDTO(user)).thenReturn(new UserResponseDTO(1L, "Test User", "test@teste.com", null, LocalDateTime.now()));

        UserResponseDTO result = userService.removeMyProfilePhoto("test@teste.com");

        assertNotNull(result);
        assertNull(result.fotoPerfilUrl());
        verify(userRepository).findByEmail("test@teste.com");
        verify(userRepository).save(user);
    }

    @Test
    void generatePasswordResetLink_Success() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));
        when(jwtUtil.generatePasswordResetToken("test@teste.com")).thenReturn("reset-token-123");

        assertDoesNotThrow(() -> userService.generatePasswordResetLink(forgotPasswordRequest));
        verify(userRepository).findByEmail("test@teste.com");
        verify(emailService).enviarEmailLinkSenha("test@teste.com", "reset-token-123");
    }

    @Test
    void generatePasswordResetLink_UserNotFound_ThrowsException() {
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> userService.generatePasswordResetLink(forgotPasswordRequest));
    }

    @Test
    void resetPassword_ValidToken_Success() {
        when(jwtUtil.isPasswordResetTokenValid("valid-reset-token")).thenReturn(true);
        when(jwtUtil.extractEmail("valid-reset-token")).thenReturn("test@teste.com");
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.of(user));

        assertDoesNotThrow(() -> userService.resetPassword(resetPasswordRequest));
        verify(userRepository).findByEmail("test@teste.com");
        verify(userRepository).save(user);
    }

    @Test
    void resetPassword_InvalidToken_ThrowsException() {
        when(jwtUtil.isPasswordResetTokenValid("valid-reset-token")).thenReturn(false);

        assertThrows(TokenInvalidoException.class,
                () -> userService.resetPassword(resetPasswordRequest));
    }

    @Test
    void resetPassword_EmailNotFound_ThrowsException() {
        when(jwtUtil.isPasswordResetTokenValid("valid-reset-token")).thenReturn(true);
        when(jwtUtil.extractEmail("valid-reset-token")).thenReturn("test@teste.com");
        when(userRepository.findByEmail("test@teste.com")).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> userService.resetPassword(resetPasswordRequest));
    }
}