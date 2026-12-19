package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.categoria.Categoria;
import com.joaovpg.economize.orcamento.Orcamento;
import com.joaovpg.economize.orcamento.OrcamentoCategoria;
import com.joaovpg.economize.orcamento.OrcamentoCategoriaId;

/** Monta a associacao entre um Orcamento e uma Categoria do mesmo Usuario. */
final class AssociacaoCategoriaOrcamento {
  private AssociacaoCategoriaOrcamento() {}

  static void associar(Orcamento orcamento, Categoria categoria) {
    var associacao = new OrcamentoCategoria();
    associacao.setId(new OrcamentoCategoriaId(orcamento.getId(), categoria.getId()));
    associacao.setOrcamento(orcamento);
    associacao.setCategoria(categoria);
    associacao.setUsuario(orcamento.getUsuario());
    orcamento.getCategorias().add(associacao);
  }
}
