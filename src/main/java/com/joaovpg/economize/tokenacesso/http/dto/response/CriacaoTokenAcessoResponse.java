package com.joaovpg.economize.tokenacesso.http.dto.response;

import com.joaovpg.economize.tokenacesso.domain.SituacaoTokenAcesso;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

public record CriacaoTokenAcessoResponse(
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
            description = "Últimos 4 caracteres do segredo.",
            examples = {"Xk9t"},
            required = true)
        String finalToken,
    @Schema(
            description = "Escopos concedidos ao token.",
            examples = {"financas:leitura"},
            required = true)
        List<String> escopos,
    @Schema(
            description = "Situação atual do token.",
            type = SchemaType.STRING,
            enumeration = {"ATIVO", "EXPIRADO", "REVOGADO"},
            required = true)
        SituacaoTokenAcesso situacao,
    @Schema(description = "Instante da criação.", required = true) Instant criadoEm,
    @Schema(description = "Instante a partir do qual o token deixa de autenticar.", required = true)
        Instant expiraEm,
    @Schema(description = "Instante da revogação, quando houver.") Instant revogadoEm,
    @Schema(description = "Último instante em que o token autenticou.") Instant ultimoUsoEm,
    @Schema(
            description =
                "Segredo completo do token. Aparece somente nesta resposta: guarde-o agora, pois a"
                    + " API não o devolve novamente.",
            examples = {"economize_pat_Xk9t..."},
            readOnly = true,
            required = true)
        String token) {

  @Override
  public String toString() {
    return "CriacaoTokenAcessoResponse[id=%s, nome=%s, finalToken=%s, escopos=%s, situacao=%s,"
        + " criadoEm=%s, expiraEm=%s, token=***]"
            .formatted(id, nome, finalToken, escopos, situacao, criadoEm, expiraEm);
  }
}
