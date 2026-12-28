package com.joaovpg.economize.shared.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.joaovpg.economize.shared.exception.ValidacaoException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ParametrosMcpTest {

  @Test
  void valoresEmBrancoViramNulo() {
    assertNull(ParametrosMcp.data("data", null));
    assertNull(ParametrosMcp.data("data", " "));
    assertNull(ParametrosMcp.mes("mes", ""));
  }

  @Test
  void valoresValidosSaoConvertidos() {
    assertEquals(LocalDate.of(2026, 3, 10), ParametrosMcp.data("data", "2026-03-10"));
    assertEquals(YearMonth.of(2026, 3), ParametrosMcp.mes("mes", "2026-03"));
    var id = UUID.randomUUID();
    assertEquals(id, ParametrosMcp.uuid("contaId", id.toString()));
  }

  @Test
  void itemEmBrancoNaListaEhErroEmVezDeRemoverOFiltro() {
    for (var lista : List.of(List.of(""), Arrays.asList((String) null))) {
      var erro =
          assertThrows(ValidacaoException.class, () -> ParametrosMcp.uuids("contaIds", lista));
      assertEquals("contaIds", erro.campo());
    }
    assertEquals(List.of(), ParametrosMcp.uuids("contaIds", List.of()));
  }

  @Test
  void anoForaDaFaixaEhRecusado() {
    for (var data : List.of("-5000-01-01", "1899-12-31", "2101-01-01")) {
      assertThrows(ValidacaoException.class, () -> ParametrosMcp.data("data", data));
    }
    for (var mes : List.of("9999-12", "+99999-12", "1899-12")) {
      assertThrows(ValidacaoException.class, () -> ParametrosMcp.mes("inicio", mes));
    }
  }

  @Test
  void formatoInvalidoGeraErroDoCampoSemEcoarOValor() {
    var dataInvalida =
        assertThrows(ValidacaoException.class, () -> ParametrosMcp.data("data", "2026-02-30"));
    assertEquals("data", dataInvalida.campo());
    assertFalse(dataInvalida.getMessage().contains("2026-02-30"));

    var mesInvalido =
        assertThrows(ValidacaoException.class, () -> ParametrosMcp.mes("inicio", "2026-3"));
    assertEquals("inicio", mesInvalido.campo());

    var uuidInvalido =
        assertThrows(ValidacaoException.class, () -> ParametrosMcp.uuid("contaId", "xyz-secreto"));
    assertEquals("contaId", uuidInvalido.campo());
    assertFalse(uuidInvalido.getMessage().contains("xyz-secreto"));
  }
}
