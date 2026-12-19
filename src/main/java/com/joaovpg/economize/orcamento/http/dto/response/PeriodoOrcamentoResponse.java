package com.joaovpg.economize.orcamento.http.dto.response;

import java.math.BigDecimal;
import java.time.YearMonth;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

public record PeriodoOrcamentoResponse(
    @Schema(
            description = "Primeiro mês do período, no formato yyyy-MM.",
            examples = {"2026-01"},
            type = SchemaType.STRING,
            required = true)
        YearMonth mesInicial,
    @Schema(
            description = "Último mês do período, no formato yyyy-MM.",
            examples = {"2026-03"},
            type = SchemaType.STRING,
            required = true)
        YearMonth mesFinal,
    @Schema(
            description = "Limite de gasto do período, em BRL.",
            examples = {"500.00"},
            format = "double",
            required = true)
        BigDecimal valorLimite,
    @Schema(
            description = "Soma das despesas efetivadas do período.",
            examples = {"0"},
            format = "double",
            required = true)
        BigDecimal realizado,
    @Schema(
            description = "Soma das despesas planejadas e das ocorrências previstas do período.",
            examples = {"0"},
            format = "double",
            required = true)
        BigDecimal planejado,
    @Schema(
            description = "Realizado somado ao planejado.",
            examples = {"0"},
            format = "double",
            required = true)
        BigDecimal consumido,
    @Schema(
            description =
                "Valor restante do limite. Pode ser negativo quando o limite é ultrapassado.",
            examples = {"500.00"},
            format = "double",
            required = true)
        BigDecimal disponivel,
    @Schema(
            description = "Indica se o consumo ultrapassou o limite do período.",
            examples = {"false"},
            required = true)
        boolean excedido) {}
