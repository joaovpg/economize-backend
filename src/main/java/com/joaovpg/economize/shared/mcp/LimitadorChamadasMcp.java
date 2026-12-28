package com.joaovpg.economize.shared.mcp;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Limite de chamadas por Token de acesso pessoal, em janelas fixas de um minuto e em memoria (ADR
 * 0018). As janelas vencidas sao removidas periodicamente, para que tokens ociosos nao acumulem.
 */
@ApplicationScoped
public class LimitadorChamadasMcp {
  private static final Duration JANELA = Duration.ofMinutes(1);

  private final int limitePorJanela;
  private final Clock relogio;
  private final ConcurrentMap<UUID, Janela> janelas = new ConcurrentHashMap<>();
  private final AtomicLong proximaLimpeza = new AtomicLong();

  @Inject
  public LimitadorChamadasMcp(
      @ConfigProperty(name = "economize.mcp.limite-chamadas-por-minuto") int limitePorJanela) {
    this(limitePorJanela, Clock.systemUTC());
  }

  LimitadorChamadasMcp(int limitePorJanela, Clock relogio) {
    this.limitePorJanela = limitePorJanela;
    this.relogio = relogio;
  }

  /** Vazio quando a chamada cabe no limite; senao, o tempo ate a janela atual terminar. */
  public Optional<Duration> registrar(UUID tokenId) {
    var agora = relogio.millis();
    limparJanelasVencidas(agora);
    var janela =
        janelas.compute(
            tokenId,
            (id, atual) ->
                atual == null || atual.vencida(agora)
                    ? new Janela(agora, 1)
                    : atual.comMaisUmaChamada());
    if (janela.contagem() <= limitePorJanela) {
      return Optional.empty();
    }
    return Optional.of(Duration.ofMillis(janela.inicio() + JANELA.toMillis() - agora));
  }

  private void limparJanelasVencidas(long agora) {
    var limpezaDevida = proximaLimpeza.get();
    if (agora < limpezaDevida
        || !proximaLimpeza.compareAndSet(limpezaDevida, agora + JANELA.toMillis())) {
      return;
    }
    janelas.forEach(
        (tokenId, janela) -> {
          if (janela.vencida(agora)) {
            janelas.remove(tokenId, janela);
          }
        });
  }

  /** Janela imutavel: cada alteracao cria outro registro, o que torna a remocao segura. */
  private record Janela(long inicio, int contagem) {
    boolean vencida(long agora) {
      return agora - inicio >= JANELA.toMillis();
    }

    Janela comMaisUmaChamada() {
      return new Janela(inicio, contagem + 1);
    }
  }
}
