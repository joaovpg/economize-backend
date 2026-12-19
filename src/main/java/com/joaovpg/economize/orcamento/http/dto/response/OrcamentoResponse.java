package com.joaovpg.economize.orcamento.http.dto.response;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

public record OrcamentoResponse(
    @Schema(
            description = "Identificador do orçamento.",
            examples = {"00000000-0000-0000-0000-000000000001"},
            required = true)
        UUID id,
    @Schema(
            description = "Nome do orçamento.",
            examples = {"Jantares fora"},
            required = true)
        String nome,
    @Schema(
            description = "Limite de gasto do período, em BRL.",
            examples = {"500.00"},
            format = "double",
            required = true)
        BigDecimal valorLimite,
    @Schema(
            description = "Quantidade de meses de cada período.",
            examples = {"1"},
            required = true)
        int mesesPorPeriodo,
    @Schema(
            description = "Mês em que o primeiro período começa, no formato yyyy-MM.",
            examples = {"2026-01"},
            type = SchemaType.STRING,
            required = true)
        YearMonth mesInicial,
    @Schema(description = "Categorias associadas ao orçamento.", required = true)
        List<CategoriaOrcamentoResponse> categorias,
    @Schema(
            description =
                "Período que contém a data atual no fuso do usuário, ou o primeiro período quando o"
                    + " orçamento ainda não começou.",
            required = true)
        PeriodoOrcamentoResponse periodoReferencia) {}
