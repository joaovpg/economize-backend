package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.categoria.CategoriaRepository;
import com.joaovpg.economize.orcamento.OrcamentoRepository;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class EditarOrcamento {
  private final UsuarioRepository usuarioRepository;
  private final OrcamentoRepository orcamentoRepository;
  private final CategoriaRepository categoriaRepository;
  private final ApurarConsumoOrcamento apurarConsumo;

  public EditarOrcamento(
      UsuarioRepository usuarioRepository,
      OrcamentoRepository orcamentoRepository,
      CategoriaRepository categoriaRepository,
      ApurarConsumoOrcamento apurarConsumo) {
    this.usuarioRepository = usuarioRepository;
    this.orcamentoRepository = orcamentoRepository;
    this.categoriaRepository = categoriaRepository;
    this.apurarConsumo = apurarConsumo;
  }

  @Transactional
  public OrcamentoResultado executar(Comando comando) {
    var usuario =
        usuarioRepository
            .buscarAtivo(comando.usuarioId())
            .orElseThrow(OrcamentoValidacao::usuarioNaoEncontrado);
    var orcamento =
        orcamentoRepository
            .buscarDoUsuarioParaEdicao(comando.orcamentoId(), usuario.getId())
            .orElseThrow(OrcamentoValidacao::orcamentoNaoEncontrado);
    var nome = OrcamentoValidacao.nome(comando.nome());
    var valorLimite = OrcamentoValidacao.valorLimite(comando.valorLimite());
    var mesesPorPeriodo = OrcamentoValidacao.mesesPorPeriodo(comando.mesesPorPeriodo());
    OrcamentoValidacao.nomeDisponivel(
        orcamentoRepository, usuario.getId(), nome, orcamento.getId());

    var solicitadas = new LinkedHashSet<>(comando.categoriaIds());
    var associadas = new HashSet<UUID>();
    orcamento.getCategorias().forEach(a -> associadas.add(a.getId().getCategoriaId()));
    var novas =
        solicitadas.stream().filter(categoriaId -> !associadas.contains(categoriaId)).toList();
    // Categorias ja associadas seguem permitidas mesmo inativas; so as novas exigem Categoria
    // ativa.
    var categoriasNovas =
        OrcamentoValidacao.categoriasAtivas(categoriaRepository, usuario.getId(), novas);

    orcamento.getCategorias().removeIf(a -> !solicitadas.contains(a.getId().getCategoriaId()));
    categoriasNovas.forEach(
        categoria -> AssociacaoCategoriaOrcamento.associar(orcamento, categoria));

    orcamento.setNome(nome);
    orcamento.setValorLimite(valorLimite);
    orcamento.setMesesPorPeriodo(mesesPorPeriodo);
    orcamento.setMesInicial(comando.mesInicial().atDay(1));
    OrcamentoValidacao.flush(orcamentoRepository);

    return apurarConsumo.resultadoDeReferencia(usuario, orcamento);
  }

  public record Comando(
      UUID usuarioId,
      UUID orcamentoId,
      String nome,
      BigDecimal valorLimite,
      int mesesPorPeriodo,
      YearMonth mesInicial,
      List<UUID> categoriaIds) {}
}
