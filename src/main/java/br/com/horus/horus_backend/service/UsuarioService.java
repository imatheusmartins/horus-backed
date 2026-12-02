package br.com.horus.horus_backend.service;

import br.com.horus.horus_backend.dto.usuario.*;
import br.com.horus.horus_backend.model.Usuario;
import br.com.horus.horus_backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UsuarioResponseDTO buscarPorId(Long id) {
        return toResponse(buscarUsuario(id));
    }

    public UsuarioResponseDTO atualizar(Long id, UsuarioRequestDTO dto) {
        Usuario usuario = buscarUsuario(id);

        usuario.setNome(dto.getNome().trim());
        usuario.setEmail(dto.getEmail().trim().toLowerCase(Locale.ROOT));
        if (dto.getSenha() != null && !dto.getSenha().isEmpty()) {
            // Nunca persistir senha em texto claro: sempre armazenar o hash bcrypt.
            usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
        }

        usuarioRepository.save(usuario);
        return toResponse(usuario);
    }

    public void deletar(Long id) {
        buscarUsuario(id);
        usuarioRepository.deleteById(id);
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario nao encontrado"));
    }

    private UsuarioResponseDTO toResponse(Usuario usuario) {
        UsuarioResponseDTO response = new UsuarioResponseDTO();
        response.setId(usuario.getId());
        response.setNome(usuario.getNome());
        response.setEmail(usuario.getEmail());
        response.setDataCadastro(usuario.getDataCadastro());
        return response;
    }
}