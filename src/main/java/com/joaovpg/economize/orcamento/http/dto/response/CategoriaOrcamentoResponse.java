package com.joaovpg.economize.orcamento.http.dto.response;

import java.util.UUID;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

public record CategoriaOrcamentoResponse(
    @Schema(
            description = "Identificador da categoria.",
            examples = {"00000000-0000-0000-0000-000000000002"},
            required = true)
        UUID id,
    @Schema(
            description = "Nome da categoria.",
            examples = {"Restaurantes"},
            required = true)
        String nome,
    @Schema(
            description = "Indica se a categoria está ativa.",
            examples = {"true"},
            required = true)
        boolean ativo) {}
