package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.categoria.CategoriaRepository;
import com.joaovpg.economize.orcamento.Orcamento;
import com.joaovpg.economize.orcamento.OrcamentoRepository;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class CadastrarOrcamento {
  private final UsuarioRepository usuarioRepository;
  private final CategoriaRepository categoriaRepository;
  private final OrcamentoRepository orcamentoRepository;
  private final ApurarConsumoOrcamento apurarConsumo;

  public CadastrarOrcamento(
      UsuarioRepository usuarioRepository,
      CategoriaRepository categoriaRepository,
      OrcamentoRepository orcamentoRepository,
      ApurarConsumoOrcamento apurarConsumo) {
    this.usuarioRepository = usuarioRepository;
    this.categoriaRepository = categoriaRepository;
    this.orcamentoRepository = orcamentoRepository;
    this.apurarConsumo = apurarConsumo;
  }

  @Transactional
  public OrcamentoResultado executar(Comando comando) {
    var nome = OrcamentoValidacao.nome(comando.nome());
    var valorLimite = OrcamentoValidacao.valorLimite(comando.valorLimite());
    var mesesPorPeriodo = OrcamentoValidacao.mesesPorPeriodo(comando.mesesPorPeriodo());
    var usuario =
        usuarioRepository
            .buscarAtivo(comando.usuarioId())
            .orElseThrow(OrcamentoValidacao::usuarioNaoEncontrado);
    var categorias =
        OrcamentoValidacao.categoriasAtivas(
            categoriaRepository, usuario.getId(), comando.categoriaIds());
    OrcamentoValidacao.nomeDisponivel(orcamentoRepository, usuario.getId(), nome);

    var orcamento = new Orcamento();
    orcamento.setUsuario(usuario);
    orcamento.setNome(nome);
    orcamento.setValorLimite(valorLimite);
    orcamento.setMesesPorPeriodo(mesesPorPeriodo);
    orcamento.setMesInicial(comando.mesInicial().atDay(1));
    orcamentoRepository.persist(orcamento);

    categorias.forEach(categoria -> AssociacaoCategoriaOrcamento.associar(orcamento, categoria));
    OrcamentoValidacao.flush(orcamentoRepository);

    return apurarConsumo.resultadoDeReferencia(usuario, orcamento);
  }

  public record Comando(
      UUID usuarioId,
      String nome,
      BigDecimal valorLimite,
      int mesesPorPeriodo,
      YearMonth mesInicial,
      List<UUID> categoriaIds) {}
}
