package com.joaovpg.economize.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

@QuarkusTest
class OrcamentoMigrationTest {
  @Inject AgroalDataSource dataSource;

  @Test
  void aplicaV12SobreHistoricoExistenteEAplicaConstraints() throws SQLException {
    var schema = "orcamento_" + UUID.randomUUID().toString().replace("-", "");
    var usuarioId = UUID.randomUUID();
    var outroUsuarioId = UUID.randomUUID();
    var categoriaId = UUID.randomUUID();
    var categoriaOutroId = UUID.randomUUID();

    try {
      flyway(schema, "11").migrate();
      try (var connection = dataSource.getConnection();
          var statement = connection.createStatement()) {
        statement.execute("SET search_path TO \"" + schema + "\"");
        inserirHistoricoLegado(statement, usuarioId, outroUsuarioId, categoriaId, categoriaOutroId);
      }

      flyway(schema, null).migrate();

      try (var connection = dataSource.getConnection();
          var statement = connection.createStatement()) {
        statement.execute("SET search_path TO \"" + schema + "\"");

        assertEquals(
            1,
            contar(
                statement,
                "SELECT COUNT(*) FROM TB003_CATEGORIA WHERE ID_REGISTRO = '%s'"
                    .formatted(categoriaId)),
            "a migration nao deve alterar as categorias existentes");

        var orcamentoId = UUID.randomUUID();
        statement.execute(
            orcamento(orcamentoId, usuarioId, "Jantares fora", "500.00", 1, "2026-03-01"));
        statement.execute(associacao(orcamentoId, categoriaId, usuarioId));
        assertEquals(
            1,
            contar(
                statement,
                "SELECT COUNT(*) FROM TB010_ORCAMENTO_CATEGORIA WHERE ID_ORCAMENTO = '%s'"
                    .formatted(orcamentoId)));

        assertRejeita(
            statement,
            "limite zero",
            orcamento(UUID.randomUUID(), usuarioId, "A", "0", 1, "2026-03-01"));
        assertRejeita(
            statement,
            "limite negativo",
            orcamento(UUID.randomUUID(), usuarioId, "B", "-1", 1, "2026-03-01"));
        assertRejeita(
            statement,
            "zero meses",
            orcamento(UUID.randomUUID(), usuarioId, "C", "10", 0, "2026-03-01"));
        assertRejeita(
            statement,
            "treze meses",
            orcamento(UUID.randomUUID(), usuarioId, "D", "10", 13, "2026-03-01"));
        assertRejeita(
            statement,
            "mes inicial fora do primeiro dia",
            orcamento(UUID.randomUUID(), usuarioId, "E", "10", 1, "2026-03-15"));
        assertRejeita(
            statement,
            "nome vazio",
            orcamento(UUID.randomUUID(), usuarioId, "   ", "10", 1, "2026-03-01"));
        assertRejeita(
            statement,
            "nome duplicado sem diferenciar caixa",
            orcamento(UUID.randomUUID(), usuarioId, "jantares FORA", "10", 1, "2026-03-01"));
        assertRejeita(
            statement,
            "categoria de outro usuario",
            associacao(orcamentoId, categoriaOutroId, usuarioId));
        assertRejeita(
            statement,
            "orcamento de outro usuario",
            associacao(orcamentoId, categoriaId, outroUsuarioId));

        statement.execute(
            "DELETE FROM TB009_ORCAMENTO WHERE ID_REGISTRO = '%s'".formatted(orcamentoId));
        assertEquals(
            0,
            contar(
                statement,
                "SELECT COUNT(*) FROM TB010_ORCAMENTO_CATEGORIA WHERE ID_ORCAMENTO = '%s'"
                    .formatted(orcamentoId)),
            "excluir o orcamento remove suas associacoes");
        assertEquals(
            1,
            contar(
                statement,
                "SELECT COUNT(*) FROM TB003_CATEGORIA WHERE ID_REGISTRO = '%s'"
                    .formatted(categoriaId)),
            "excluir o orcamento nao remove a categoria");
      }
    } finally {
      try (var connection = dataSource.getConnection();
          var statement = connection.createStatement()) {
        statement.execute("DROP SCHEMA IF EXISTS \"" + schema + "\" CASCADE");
        statement.execute("SET search_path TO public");
      }
    }
  }

  private Flyway flyway(String schema, String target) {
    var configuracao =
        Flyway.configure()
            .dataSource(dataSource)
            .schemas(schema)
            .defaultSchema(schema)
            .locations("classpath:db/migration");
    if (target != null) {
      configuracao.target(target);
    }
    return configuracao.load();
  }

  private void inserirHistoricoLegado(
      Statement statement,
      UUID usuarioId,
      UUID outroUsuarioId,
      UUID categoriaId,
      UUID categoriaOutroId)
      throws SQLException {
    statement.execute(
        """
        INSERT INTO TB001_USUARIO (ID_REGISTRO, STR_NOME, STR_EMAIL, STR_SENHA_HASH, STR_TIMEZONE)
        VALUES
            ('%s', 'Usuario', 'orc-%s@example.com', 'hash', 'America/Sao_Paulo'),
            ('%s', 'Outro', 'orc-outro-%s@example.com', 'hash', 'America/Sao_Paulo')
        """
            .formatted(usuarioId, usuarioId, outroUsuarioId, outroUsuarioId));
    statement.execute(
        """
        INSERT INTO TB003_CATEGORIA (ID_REGISTRO, ID_USUARIO, STR_NOME)
        VALUES ('%s', '%s', 'Restaurantes'), ('%s', '%s', 'Outra')
        """
            .formatted(categoriaId, usuarioId, categoriaOutroId, outroUsuarioId));
  }

  private static String orcamento(
      UUID id, UUID usuarioId, String nome, String limite, int meses, String mesInicial) {
    return """
    INSERT INTO TB009_ORCAMENTO (
        ID_REGISTRO, ID_USUARIO, STR_NOME, DEC_VALOR_LIMITE, INT_MESES_PERIODO, DAT_MES_INICIAL
    ) VALUES ('%s', '%s', '%s', %s, %d, DATE '%s')
    """
        .formatted(id, usuarioId, nome, limite, meses, mesInicial);
  }

  private static String associacao(UUID orcamentoId, UUID categoriaId, UUID usuarioId) {
    return """
    INSERT INTO TB010_ORCAMENTO_CATEGORIA (ID_ORCAMENTO, ID_CATEGORIA, ID_USUARIO)
    VALUES ('%s', '%s', '%s')
    """
        .formatted(orcamentoId, categoriaId, usuarioId);
  }

  private static void assertRejeita(Statement statement, String cenario, String sql) {
    assertThrows(SQLException.class, () -> statement.execute(sql), cenario);
  }

  private static int contar(Statement statement, String sql) throws SQLException {
    try (var resultado = statement.executeQuery(sql)) {
      resultado.next();
      return resultado.getInt(1);
    }
  }
}
