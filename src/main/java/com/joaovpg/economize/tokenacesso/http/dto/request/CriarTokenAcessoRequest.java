package com.joaovpg.economize.tokenacesso.http.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

public record CriarTokenAcessoRequest(
    @Schema(
            description = "Nome que identifica o token, por exemplo o agente que o usará.",
            examples = {"Agente de finanças"},
            maxLength = 120,
            required = true)
        @NotBlank @Size(max = 120) String nome,
    @Schema(
            description =
                "Senha atual do usuário, exigida para criar o token. Nunca é devolvida pela API.",
            examples = {"senha-segura"},
            format = "password",
            writeOnly = true,
            required = true)
        @NotBlank String senha,
    @Schema(
            description =
                "Dias até a expiração, de 1 a 365. Padrão: 90. A expiração é obrigatória.",
            examples = {"90"},
            minimum = "1",
            maximum = "365",
            defaultValue = "90")
        @Min(1) @Max(365) Integer diasValidade,
    @Schema(
            description =
                "Escopos concedidos ao token. Padrão: financas:leitura. Lista vazia ou valor"
                    + " desconhecido é inválido.",
            examples = {"financas:leitura"},
            defaultValue = "financas:leitura")
        @Size(min = 1) List<@NotBlank String> escopos) {

  @Override
  public String toString() {
    return "CriarTokenAcessoRequest[nome=%s, senha=***, diasValidade=%s, escopos=%s]"
        .formatted(nome, diasValidade, escopos);
  }
}
