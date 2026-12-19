package com.joaovpg.economize.orcamento.http.dto.request;

import com.joaovpg.economize.orcamento.http.FormatoAnoMes;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

public record EditarOrcamentoRequest(
    @Schema(
            description =
                "Novo nome do orçamento, sem diferenciar caixa dos demais orçamentos do usuário.",
            examples = {"Jantares fora"},
            maxLength = 120,
            required = true)
        @NotBlank String nome,
    @Schema(
            description = "Novo limite de gasto do período, em BRL. Deve ser positivo.",
            examples = {"500.00"},
            format = "double",
            required = true)
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 15, fraction = 4) BigDecimal valorLimite,
    @Schema(
            description = "Nova quantidade de meses de cada período, de 1 a 12.",
            examples = {"1"},
            minimum = "1",
            maximum = "12",
            required = true)
        @NotNull @Min(1) @Max(12) Integer mesesPorPeriodo,
    @Schema(
            description = "Novo mês em que o primeiro período começa, no formato yyyy-MM.",
            examples = {"2026-01"},
            pattern = "^" + FormatoAnoMes.REGEX + "$",
            required = true)
        @NotNull @Pattern(regexp = FormatoAnoMes.REGEX) String mesInicial,
    @Schema(
            description =
                "Categorias do orçamento após a edição. Substituem as atuais: uma categoria nova"
                    + " exige categoria ativa do usuário, e uma categoria já associada pode"
                    + " permanecer mesmo que tenha sido inativada. Identificadores repetidos são"
                    + " ignorados.",
            required = true)
        @NotEmpty List<@NotNull UUID> categoriaIds) {}
