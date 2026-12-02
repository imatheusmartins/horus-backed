package br.com.horus.horus_backend.controller;

import br.com.horus.horus_backend.model.Usuario;
import br.com.horus.horus_backend.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Value("${local.server.port}")
    private int port;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void setUp() {
        usuarioRepository.deleteAll();

        Usuario usuario = new Usuario();
        usuario.setNome("Maria");
        usuario.setEmail("maria@horus.com");
        usuario.setSenha(passwordEncoder.encode("123456"));
        usuarioRepository.save(usuario);
    }

    @Test
    void deveRealizarLoginComCampoPassword() throws Exception {
        Map<String, String> payload = Map.of(
                "email", "MARIA@HORUS.COM",
                "password", "123456"
        );

        HttpResponse<String> response = sendPost("/api/auth/login", payload);
        Map<?, ?> responseBody = objectMapper.readValue(response.body(), Map.class);

        assertEquals(200, response.statusCode());
        assertEquals("maria@horus.com", responseBody.get("email"));
        assertEquals("Maria", responseBody.get("nome"));
        assertEquals("token-provisorio", responseBody.get("token"));
    }

    @Test
    void deveRetornar401QuandoSenhaForInvalida() throws Exception {
        Map<String, String> payload = Map.of(
                "email", "maria@horus.com",
                "senha", "errada"
        );

        HttpResponse<String> response = sendPost("/auth/login", payload);
        Map<?, ?> responseBody = objectMapper.readValue(response.body(), Map.class);

        assertEquals(401, response.statusCode());
        assertEquals("Email ou senha inválidos", responseBody.get("message"));
    }

    @Test
    void naoDeveAutenticarEnviandoOHashDaSenha() throws Exception {
        String hashSalvo = usuarioRepository.findByEmail("maria@horus.com").orElseThrow().getSenha();

        HttpResponse<String> response = sendPost("/auth/login", Map.of(
                "email", "maria@horus.com",
                "senha", hashSalvo
        ));

        assertEquals(401, response.statusCode());
    }

    @Test
    void deveBloquearLoginAposTentativasInvalidasConsecutivas() throws Exception {
        Usuario usuario = new Usuario();
        usuario.setNome("Joao");
        usuario.setEmail("bloqueio@horus.com");
        usuario.setSenha(passwordEncoder.encode("senha-correta"));
        usuarioRepository.save(usuario);

        for (int i = 0; i < 5; i++) {
            HttpResponse<String> falha = sendPost("/auth/login", Map.of(
                    "email", "bloqueio@horus.com",
                    "senha", "errada"
            ));
            assertEquals(401, falha.statusCode());
        }

        HttpResponse<String> bloqueado = sendPost("/auth/login", Map.of(
                "email", "bloqueio@horus.com",
                "senha", "senha-correta"
        ));

        assertEquals(429, bloqueado.statusCode());
    }

    @Test
    void deveArmazenarHashAoAtualizarSenhaDoUsuario() throws Exception {
        Usuario usuario = usuarioRepository.findByEmail("maria@horus.com").orElseThrow();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/usuarios/" + usuario.getId()))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of(
                        "nome", "Maria",
                        "email", "maria@horus.com",
                        "senha", "nova-senha-123"
                ))))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        String senhaSalva = usuarioRepository.findById(usuario.getId()).orElseThrow().getSenha();
        assertNotEquals("nova-senha-123", senhaSalva);
        assertTrue(passwordEncoder.matches("nova-senha-123", senhaSalva));
    }

    @Test
    void deveIncluirCabecalhosDeSeguranca() throws Exception {
        HttpResponse<String> response = sendPost("/auth/login", Map.of(
                "email", "maria@horus.com",
                "senha", "123456"
        ));

        assertEquals("nosniff", response.headers().firstValue("X-Content-Type-Options").orElse(null));
        assertEquals("DENY", response.headers().firstValue("X-Frame-Options").orElse(null));
        assertTrue(response.headers().firstValue("X-Request-Id").isPresent());
    }

    private HttpResponse<String> sendPost(String path, Map<String, String> payload) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
