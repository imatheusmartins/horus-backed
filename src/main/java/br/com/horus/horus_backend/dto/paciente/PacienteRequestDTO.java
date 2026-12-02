package br.com.horus.horus_backend.dto.paciente;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDate;

@Data
public class PacienteRequestDTO {
    @NotBlank(message = "Nome e obrigatorio")
    @Size(max = 120, message = "Nome deve ter no maximo 120 caracteres")
    private String nome;

    @Past(message = "Data de nascimento deve estar no passado")
    private LocalDate dataNascimento;

    @Pattern(regexp = "\\d{11}", message = "CPF deve conter 11 digitos numericos")
    private String cpf;

    @NotNull(message = "Usuario e obrigatorio")
    private Long usuarioId;
}
