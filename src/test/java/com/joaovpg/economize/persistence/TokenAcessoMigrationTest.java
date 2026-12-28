package com.joaovpg.economize.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

@QuarkusTest
class TokenAcessoMigrationTest {
  private static final String HASH_VALIDO = "a".repeat(64);

  @Inject AgroalDataSource dataSource;

  @Test
  void aplicaV13SobreHistoricoExistenteEAplicaConstraints() throws SQLException {
    var schema = "token_acesso_" + UUID.randomUUID().toString().replace("-", "");
    var usuarioId = UUID.randomUUID();
    var tokenId = UUID.randomUUID();

    try {
      flyway(schema, "12").migrate();
      comSchema(schema, statement -> statement.execute(usuario(usuarioId)));

      flyway(schema, null).migrate();

      comSchema(schema, statement -> verificaConstraints(statement, schema, usuarioId, tokenId));
    } finally {
      try (var connection = dataSource.getConnection();
          var statement = connection.createStatement()) {
        statement.execute("DROP SCHEMA IF EXISTS \"" + schema + "\" CASCADE");
      }
    }
  }

  private static void verificaConstraints(
      Statement statement, String schema, UUID usuarioId, UUID tokenId) throws SQLException {
    statement.execute(token(tokenId, usuarioId, "Agente", HASH_VALIDO, "90"));
    statement.execute(escopo(tokenId, "financas:leitura"));
    assertEquals(
        1,
        contar(
            statement,
            "SELECT COUNT(*) FROM TB012_TOKEN_ACESSO_ESCOPO WHERE ID_TOKEN = '%s'"
                .formatted(tokenId)),
        "um token valido com escopo de leitura deve ser aceito");
    assertEquals(
        1,
        contar(
            statement,
            """
            SELECT COUNT(*) FROM pg_indexes
            WHERE schemaname = '%s' AND indexname = 'ix011_01_usuario'
            """
                .formatted(schema)),
        "o indice por usuario deve existir");

    assertRejeita(
        statement,
        "CK011_01_NOME",
        token(UUID.randomUUID(), usuarioId, "   ", "b".repeat(64), "90"));
    assertRejeita(
        statement,
        "CK011_02_HASH",
        token(UUID.randomUUID(), usuarioId, "Maiusculas", "A".repeat(64), "90"));
    assertRejeita(
        statement,
        "CK011_02_HASH",
        token(UUID.randomUUID(), usuarioId, "Curto", "a".repeat(63), "90"));
    assertRejeita(
        statement,
        "CK011_03_EXPIRACAO",
        token(UUID.randomUUID(), usuarioId, "Expirado", "c".repeat(64), "-1"));
    assertRejeita(
        statement,
        "UK011_01_HASH",
        token(UUID.randomUUID(), usuarioId, "Duplicado", HASH_VALIDO, "90"));
    assertRejeita(
        statement,
        "FK011_01_USUARIO",
        token(UUID.randomUUID(), UUID.randomUUID(), "Orfao", "d".repeat(64), "90"));
    assertRejeita(statement, "CK012_01_ESCOPO", escopo(tokenId, "financas:escrita"));
    assertRejeita(statement, "PK012_TOKEN_ACESSO_ESCOPO", escopo(tokenId, "financas:leitura"));

    statement.execute("DELETE FROM TB011_TOKEN_ACESSO WHERE ID_REGISTRO = '%s'".formatted(tokenId));
    assertEquals(
        0,
        contar(
            statement,
            "SELECT COUNT(*) FROM TB012_TOKEN_ACESSO_ESCOPO WHERE ID_TOKEN = '%s'"
                .formatted(tokenId)),
        "excluir o token remove seus escopos");
  }

  /**
   * Executa a acao numa conexao com o search_path do schema de teste e o restaura antes de devolver
   * a conexao ao pool. Sem isso, outras classes que reutilizam a conexao falham apos o DROP SCHEMA.
   */
  private void comSchema(String schema, AcaoSql acao) throws SQLException {
    try (var connection = dataSource.getConnection();
        var statement = connection.createStatement()) {
      statement.execute("SET search_path TO \"" + schema + "\"");
      try {
        acao.executar(statement);
      } finally {
        statement.execute("SET search_path TO public");
      }
    }
  }

  @FunctionalInterface
  private interface AcaoSql {
    void executar(Statement statement) throws SQLException;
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

  private static String usuario(UUID usuarioId) {
    return """
    INSERT INTO TB001_USUARIO (ID_REGISTRO, STR_NOME, STR_EMAIL, STR_SENHA_HASH, STR_TIMEZONE)
    VALUES ('%s', 'Usuario', 'token-%s@example.com', 'hash', 'America/Sao_Paulo')
    """
        .formatted(usuarioId, usuarioId);
  }

  private static String token(
      UUID id, UUID usuarioId, String nome, String hash, String diasExpiracao) {
    return """
    INSERT INTO TB011_TOKEN_ACESSO (
        ID_REGISTRO, ID_USUARIO, STR_NOME, STR_HASH, STR_FINAL, DHR_EXPIRACAO
    ) VALUES (
        '%s', '%s', '%s', '%s', 'Xk9t', CURRENT_TIMESTAMP + INTERVAL '%s days'
    )
    """
        .formatted(id, usuarioId, nome, hash, diasExpiracao);
  }

  private static String escopo(UUID tokenId, String escopo) {
    return """
    INSERT INTO TB012_TOKEN_ACESSO_ESCOPO (ID_TOKEN, STR_ESCOPO) VALUES ('%s', '%s')
    """
        .formatted(tokenId, escopo);
  }

  private static void assertRejeita(Statement statement, String constraint, String sql) {
    var erro = assertThrows(SQLException.class, () -> statement.execute(sql), constraint);
    assertTrue(
        erro.getMessage().toUpperCase().contains(constraint),
        () -> "esperada " + constraint + ", mas veio " + erro.getMessage());
  }

  private static int contar(Statement statement, String sql) throws SQLException {
    try (var resultado = statement.executeQuery(sql)) {
      resultado.next();
      return resultado.getInt(1);
    }
  }
}
