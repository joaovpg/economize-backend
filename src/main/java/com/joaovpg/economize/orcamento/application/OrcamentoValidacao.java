package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.categoria.Categoria;
import com.joaovpg.economize.categoria.CategoriaRepository;
import com.joaovpg.economize.orcamento.OrcamentoRepository;
import com.joaovpg.economize.orcamento.domain.PeriodoOrcamento;
import com.joaovpg.economize.shared.exception.RecursoNaoEncontradoException;
import com.joaovpg.economize.shared.exception.RegraNegocioException;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

final class OrcamentoValidacao {
  private static final int TAMANHO_MAXIMO_NOME = 120;
  private static final String CONSTRAINT_NOME_USUARIO = "uk009_02_nome_usuario";

  private OrcamentoValidacao() {}

  static String nome(String nome) {
    if (nome == null || nome.isBlank() || nome.strip().length() > TAMANHO_MAXIMO_NOME) {
      throw new RegraNegocioException("NOME_ORCAMENTO_INVALIDO", "Nome do orcamento invalido");
    }
    return nome.strip();
  }

  static BigDecimal valorLimite(BigDecimal valorLimite) {
    if (valorLimite == null
        || valorLimite.signum() <= 0
        || valorLimite.scale() > 4
        || valorLimite.setScale(4, RoundingMode.UNNECESSARY).precision() > 19) {
      throw new RegraNegocioException(
          "VALOR_LIMITE_INVALIDO", "Valor limite do orcamento invalido");
    }
    return valorLimite;
  }

  static int mesesPorPeriodo(int mesesPorPeriodo) {
    if (mesesPorPeriodo < PeriodoOrcamento.MESES_POR_PERIODO_MINIMO
        || mesesPorPeriodo > PeriodoOrcamento.MESES_POR_PERIODO_MAXIMO) {
      throw new RegraNegocioException(
          "MESES_PERIODO_INVALIDO", "Quantidade de meses por periodo invalida");
    }
    return mesesPorPeriodo;
  }

  /**
   * Quantidade de Periodos do historico: padrao quando ausente, dentro dos limites quando
   * informada.
   */
  static int quantidadePeriodos(Integer quantidade) {
    if (quantidade == null) {
      return PeriodoOrcamento.QUANTIDADE_PERIODOS_PADRAO;
    }
    if (quantidade < PeriodoOrcamento.QUANTIDADE_PERIODOS_MINIMA
        || quantidade > PeriodoOrcamento.QUANTIDADE_PERIODOS_MAXIMA) {
      throw new ValidacaoException(
          "quantidade",
          "Quantidade de periodos deve estar entre %d e %d"
              .formatted(
                  PeriodoOrcamento.QUANTIDADE_PERIODOS_MINIMA,
                  PeriodoOrcamento.QUANTIDADE_PERIODOS_MAXIMA));
    }
    return quantidade;
  }

  /**
   * Categorias ativas do Usuario, sem repeticao. Identificadores inexistentes, alheios ou inativos
   * sao recurso nao encontrado, como nos filtros de Transacoes.
   */
  static List<Categoria> categoriasAtivas(
      CategoriaRepository repository, UUID usuarioId, List<UUID> categoriaIds) {
    return new LinkedHashSet<>(categoriaIds)
        .stream()
            .map(
                categoriaId ->
                    repository
                        .buscarAtivaDoUsuario(categoriaId, usuarioId)
                        .orElseThrow(OrcamentoValidacao::categoriaNaoEncontrada))
            .toList();
  }

  static void nomeDisponivel(OrcamentoRepository repository, UUID usuarioId, String nome) {
    if (repository.existeComNome(usuarioId, nome)) {
      throw nomeDuplicado();
    }
  }

  static void nomeDisponivel(
      OrcamentoRepository repository, UUID usuarioId, String nome, UUID ignorarId) {
    if (repository.existeOutroComNome(usuarioId, nome, ignorarId)) {
      throw nomeDuplicado();
    }
  }

  static void flush(OrcamentoRepository repository) {
    try {
      repository.flush();
    } catch (org.hibernate.exception.ConstraintViolationException exception) {
      if (CONSTRAINT_NOME_USUARIO.equalsIgnoreCase(exception.getConstraintName())) {
        throw nomeDuplicado();
      }
      throw exception;
    }
  }

  static RecursoNaoEncontradoException usuarioNaoEncontrado() {
    return new RecursoNaoEncontradoException("RECURSO_NAO_ENCONTRADO", "Usuario nao encontrado");
  }

  static RecursoNaoEncontradoException orcamentoNaoEncontrado() {
    return new RecursoNaoEncontradoException("RECURSO_NAO_ENCONTRADO", "Orcamento nao encontrado");
  }

  private static RecursoNaoEncontradoException categoriaNaoEncontrada() {
    return new RecursoNaoEncontradoException("RECURSO_NAO_ENCONTRADO", "Categoria nao encontrada");
  }

  private static RegraNegocioException nomeDuplicado() {
    return new RegraNegocioException(
        "NOME_ORCAMENTO_DUPLICADO", "Ja existe um orcamento com esse nome");
  }
}
