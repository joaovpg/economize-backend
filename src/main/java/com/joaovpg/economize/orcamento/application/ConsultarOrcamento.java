package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.orcamento.OrcamentoRepository;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.UUID;

@ApplicationScoped
public class ConsultarOrcamento {
  private final UsuarioRepository usuarioRepository;
  private final OrcamentoRepository orcamentoRepository;
  private final ApurarConsumoOrcamento apurarConsumo;

  public ConsultarOrcamento(
      UsuarioRepository usuarioRepository,
      OrcamentoRepository orcamentoRepository,
      ApurarConsumoOrcamento apurarConsumo) {
    this.usuarioRepository = usuarioRepository;
    this.orcamentoRepository = orcamentoRepository;
    this.apurarConsumo = apurarConsumo;
  }

  @Transactional
  public OrcamentoResultado executar(UUID usuarioId, UUID orcamentoId) {
    var usuario =
        usuarioRepository
            .buscarAtivo(usuarioId)
            .orElseThrow(OrcamentoValidacao::usuarioNaoEncontrado);
    var orcamento =
        orcamentoRepository
            .buscarDoUsuario(orcamentoId, usuarioId)
            .orElseThrow(OrcamentoValidacao::orcamentoNaoEncontrado);
    return apurarConsumo.resultadoDeReferencia(usuario, orcamento);
  }
}
