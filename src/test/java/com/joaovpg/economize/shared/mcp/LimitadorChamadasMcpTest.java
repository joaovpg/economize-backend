package com.joaovpg.economize.shared.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LimitadorChamadasMcpTest {

  @Test
  void bloqueiaAcimaDoLimiteNaJanelaEInformaQuantoFalta() {
    var relogio = new RelogioManual(Instant.parse("2026-03-01T10:00:00Z"));
    var limitador = new LimitadorChamadasMcp(2, relogio);
    var token = UUID.randomUUID();

    assertTrue(limitador.registrar(token).isEmpty());
    assertTrue(limitador.registrar(token).isEmpty());

    relogio.avancar(Duration.ofSeconds(20));
    var espera = limitador.registrar(token);
    assertTrue(espera.isPresent());
    assertEquals(Duration.ofSeconds(40), espera.get());
  }

  @Test
  void novaJanelaLiberaAsChamadas() {
    var relogio = new RelogioManual(Instant.parse("2026-03-01T10:00:00Z"));
    var limitador = new LimitadorChamadasMcp(1, relogio);
    var token = UUID.randomUUID();

    assertTrue(limitador.registrar(token).isEmpty());
    assertTrue(limitador.registrar(token).isPresent());

    relogio.avancar(Duration.ofMinutes(1));
    assertTrue(limitador.registrar(token).isEmpty());
  }

  @Test
  void limiteEhPorToken() {
    var relogio = new RelogioManual(Instant.parse("2026-03-01T10:00:00Z"));
    var limitador = new LimitadorChamadasMcp(1, relogio);

    assertTrue(limitador.registrar(UUID.randomUUID()).isEmpty());
    assertTrue(limitador.registrar(UUID.randomUUID()).isEmpty());
  }

  private static final class RelogioManual extends Clock {
    private Instant instante;

    RelogioManual(Instant instante) {
      this.instante = instante;
    }

    void avancar(Duration duracao) {
      instante = instante.plus(duracao);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instante;
    }
  }
}
