package br.com.horus.horus_backend.service;

import br.com.horus.horus_backend.dto.auth.AuthResponseDTO;
import br.com.horus.horus_backend.dto.auth.LoginRequestDTO;
import br.com.horus.horus_backend.dto.auth.RegisterRequestDTO;
import br.com.horus.horus_backend.exception.AuthException;
import br.com.horus.horus_backend.exception.ConflictException;
import br.com.horus.horus_backend.model.Usuario;
import br.com.horus.horus_backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final LoginAttemptService loginAttemptService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthResponseDTO register(RegisterRequestDTO dto) {
        String normalizedEmail = normalizeEmail(dto.getEmail());

        if (usuarioRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new ConflictException("Email já cadastrado");
        }

        Usuario usuario = new Usuario();
        usuario.setNome(dto.getNome().trim());
        usuario.setEmail(normalizedEmail);
        usuario.setSenha(passwordEncoder.encode(dto.getSenha()));

        usuarioRepository.save(usuario);
        log.info("AUDIT event=USER_REGISTERED usuarioId={}", usuario.getId());

        return buildAuthResponse(usuario);
    }

    public AuthResponseDTO login(LoginRequestDTO dto) {
        String normalizedEmail = normalizeEmail(dto.getEmail());

        if (loginAttemptService.isBlocked(normalizedEmail)) {
            log.warn("AUDIT event=LOGIN_BLOCKED email={}", normalizedEmail);
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Muitas tentativas de login. Tente novamente em alguns minutos.");
        }

        Usuario usuario = usuarioRepository.findByEmail(normalizedEmail).orElse(null);

        if (usuario == null || !passwordMatches(dto.getSenha(), usuario)) {
            loginAttemptService.registerFailure(normalizedEmail);
            log.warn("AUDIT event=LOGIN_FAILURE email={}", normalizedEmail);
            throw new AuthException("Email ou senha inválidos");
        }

        loginAttemptService.registerSuccess(normalizedEmail);
        log.info("AUDIT event=LOGIN_SUCCESS usuarioId={}", usuario.getId());
        return buildAuthResponse(usuario);
    }

    private boolean passwordMatches(String rawPassword, Usuario usuario) {
        String storedPassword = usuario.getSenha();

        if (isBcryptHash(storedPassword)) {
            return passwordEncoder.matches(rawPassword, storedPassword);
        }

        // Migracao de registros legados em texto claro: so vale quando o valor salvo NAO e um hash,
        // impedindo que alguem autentique enviando o proprio hash bcrypt como senha.
        if (storedPassword != null && storedPassword.equals(rawPassword)) {
            usuario.setSenha(passwordEncoder.encode(rawPassword));
            usuarioRepository.save(usuario);
            return true;
        }

        return false;
    }

    private boolean isBcryptHash(String value) {
        return value != null && value.matches("^\\$2[aby]?\\$\\d{2}\\$.{53}$");
    }

    private AuthResponseDTO buildAuthResponse(Usuario usuario) {
        AuthResponseDTO response = new AuthResponseDTO();
        response.setId(usuario.getId());
        response.setNome(usuario.getNome());
        response.setEmail(usuario.getEmail());
        response.setToken("token-provisorio");
        return response;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
