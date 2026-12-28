package com.joaovpg.economize.tokenacesso.http.dto.response;

import com.joaovpg.economize.tokenacesso.domain.SituacaoTokenAcesso;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

public record TokenAcessoResponse(
    @Schema(
            description = "Identificador do token.",
            examples = {"00000000-0000-0000-0000-000000000001"},
            required = true)
        UUID id,
    @Schema(
            description = "Nome que identifica o token.",
            examples = {"Agente de finanças"},
            required = true)
        String nome,
    @Schema(
            description = "Últimos 4 caracteres do segredo, para reconhecer o token na listagem.",
            examples = {"Xk9t"},
            required = true)
        String finalToken,
    @Schema(
            description = "Escopos concedidos ao token.",
            examples = {"financas:leitura"},
            required = true)
        List<String> escopos,
    @Schema(
            description =
                "Situação atual. Revogação prevalece sobre expiração. Somente ATIVO autentica.",
            type = SchemaType.STRING,
            enumeration = {"ATIVO", "EXPIRADO", "REVOGADO"},
            required = true)
        SituacaoTokenAcesso situacao,
    @Schema(description = "Instante da criação.", required = true) Instant criadoEm,
    @Schema(description = "Instante a partir do qual o token deixa de autenticar.", required = true)
        Instant expiraEm,
    @Schema(description = "Instante da revogação, quando houver.") Instant revogadoEm,
    @Schema(description = "Último instante em que o token autenticou, com precisão de 5 minutos.")
        Instant ultimoUsoEm) {}
