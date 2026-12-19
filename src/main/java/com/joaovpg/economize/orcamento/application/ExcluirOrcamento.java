package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.orcamento.OrcamentoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.UUID;

/** Remove o Orcamento e suas associacoes com Categorias; as Transacoes nao sao alteradas. */
@ApplicationScoped
public class ExcluirOrcamento {
  private final OrcamentoRepository orcamentoRepository;

  public ExcluirOrcamento(OrcamentoRepository orcamentoRepository) {
    this.orcamentoRepository = orcamentoRepository;
  }

  @Transactional
  public void executar(UUID usuarioId, UUID orcamentoId) {
    var orcamento =
        orcamentoRepository
            .buscarDoUsuarioParaEdicao(orcamentoId, usuarioId)
            .orElseThrow(OrcamentoValidacao::orcamentoNaoEncontrado);
    orcamentoRepository.delete(orcamento);
  }
}
