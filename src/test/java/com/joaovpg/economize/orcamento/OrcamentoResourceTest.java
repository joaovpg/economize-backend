package com.joaovpg.economize.orcamento;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.joaovpg.economize.categoria.Categoria;
import com.joaovpg.economize.categoria.CategoriaRepository;
import com.joaovpg.economize.conta.ContaFinanceira;
import com.joaovpg.economize.conta.ContaFinanceiraRepository;
import com.joaovpg.economize.usuario.Usuario;
import com.joaovpg.economize.usuario.UsuarioRepository;
import de.mkammerer.argon2.Argon2Factory;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class OrcamentoResourceTest {
  private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
  private static final YearMonth MES = YearMonth.now(FUSO);
  private static final String INDEFINIDO = "{\"tipo\":\"INDEFINIDO\"}";

  @Inject UsuarioRepository usuarioRepository;
  @Inject CategoriaRepository categoriaRepository;
  @Inject ContaFinanceiraRepository contaRepository;

  private String email;
  private String outroEmail;

  @BeforeEach
  void prepararUsuarios() {
    email = "orcamento-" + UUID.randomUUID() + "@example.com";
    outroEmail = "orcamento-outro-" + UUID.randomUUID() + "@example.com";
    criarUsuario(email, "Pessoa de teste");
    criarUsuario(outroEmail, "Outra pessoa");
  }

  @Test
  void cadastraOrcamentoComPeriodoDeReferenciaCalculadoNoFusoDoUsuario() {
    var token = autenticar(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    var delivery = criarCategoria(email, "Delivery", true);
    var mesAtual = YearMonth.now(FUSO);
    var mesInicial = mesAtual.minusMonths(4);

    var resposta =
        given()
            .auth()
            .oauth2(token)
            .contentType("application/json")
            .body(
                corpo(
                    "  Jantares fora  ",
                    "500.00",
                    3,
                    mesInicial.toString(),
                    List.of(restaurantes, delivery)))
            .when()
            .post("/api/orcamentos")
            .then()
            .statusCode(201)
            .body("id", notNullValue())
            .body("nome", equalTo("Jantares fora"))
            .body("mesesPorPeriodo", equalTo(3))
            .body("mesInicial", equalTo(mesInicial.toString()))
            .body("categorias", hasSize(2))
            .body(
                "categorias.find { it.id == '%s' }.nome".formatted(restaurantes),
                equalTo("Restaurantes"))
            .body("categorias.find { it.id == '%s' }.ativo".formatted(restaurantes), equalTo(true))
            .body("periodoReferencia.mesInicial", equalTo(mesAtual.minusMonths(1).toString()))
            .body("periodoReferencia.mesFinal", equalTo(mesAtual.plusMonths(1).toString()))
            .body("periodoReferencia.excedido", equalTo(false))
            .extract()
            .response();

    assertDinheiro(resposta.jsonPath().getString("valorLimite"), "500.00");
    assertDinheiro(resposta.jsonPath().getString("periodoReferencia.valorLimite"), "500.00");
    assertDinheiro(resposta.jsonPath().getString("periodoReferencia.realizado"), "0");
    assertDinheiro(resposta.jsonPath().getString("periodoReferencia.planejado"), "0");
    assertDinheiro(resposta.jsonPath().getString("periodoReferencia.consumido"), "0");
    assertDinheiro(resposta.jsonPath().getString("periodoReferencia.disponivel"), "500.00");
  }

  @Test
  void orcamentoQueAindaNaoComecouUsaOPrimeiroPeriodo() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Viagens", true);
    var mesFuturo = YearMonth.now(FUSO).plusMonths(2);

    given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(corpo("Viagem", "2000.00", 12, mesFuturo.toString(), List.of(categoria)))
        .when()
        .post("/api/orcamentos")
        .then()
        .statusCode(201)
        .body("periodoReferencia.mesInicial", equalTo(mesFuturo.toString()))
        .body("periodoReferencia.mesFinal", equalTo(mesFuturo.plusMonths(11).toString()));
  }

  @Test
  void periodoDeReferenciaUsaODiaAtualNoFusoDoUsuarioNaoNoDoServidor() {
    var fusoUsuario = ZoneId.of("Pacific/Kiritimati");
    var emailDoFuso = "orcamento-fuso-" + UUID.randomUUID() + "@example.com";
    criarUsuario(emailDoFuso, "Pessoa de outro fuso", fusoUsuario.getId());
    var token = autenticar(emailDoFuso);
    var categoria = criarCategoria(emailDoFuso, "Mercado", true);
    // Orcamento mensal iniciado dois meses antes do mes atual do fuso do usuario: o periodo de
    // referencia deve ser o mes atual, nao o do fuso do servidor, que pode estar um mes atras.
    var mesInicial = YearMonth.now(fusoUsuario).minusMonths(2);

    var antes = YearMonth.now(fusoUsuario);
    var resposta =
        given()
            .auth()
            .oauth2(token)
            .contentType("application/json")
            .body(corpo("Mercado", "500.00", 1, mesInicial.toString(), List.of(categoria)))
            .when()
            .post("/api/orcamentos")
            .then()
            .statusCode(201)
            .extract()
            .response();
    var depois = YearMonth.now(fusoUsuario);

    var inicioReferencia =
        YearMonth.parse(resposta.jsonPath().getString("periodoReferencia.mesInicial"));
    assertTrue(
        List.of(antes, depois).contains(inicioReferencia),
        "Periodo de referencia "
            + inicioReferencia
            + " deveria ser "
            + antes
            + " (fuso do usuario)");
  }

  @Test
  void rejeitaCamposInvalidosComErroDeValidacao() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Mercado", true);

    cadastrarInvalido(token, corpo(" ", "500.00", 1, "2026-01", List.of(categoria)));
    cadastrarInvalido(token, corpo("Mercado", "0", 1, "2026-01", List.of(categoria)));
    cadastrarInvalido(token, corpo("Mercado", "-10", 1, "2026-01", List.of(categoria)));
    cadastrarInvalido(token, corpo("Mercado", "500.00", 0, "2026-01", List.of(categoria)));
    cadastrarInvalido(token, corpo("Mercado", "500.00", 13, "2026-01", List.of(categoria)));
    cadastrarInvalido(token, corpo("Mercado", "500.00", 1, "2026-01", List.of()));
  }

  @Test
  void rejeitaMesInicialForaDoFormatoAnoMes() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Mercado", true);

    cadastrarInvalido(token, corpo("Mercado", "500.00", 1, "2026-13", List.of(categoria)));
  }

  @Test
  void rejeitaNomeDuplicadoSemDiferenciarCaixa() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    cadastrar(token, "Jantares fora", List.of(categoria)).statusCode(201);

    given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(corpo("  JANTARES FORA ", "300.00", 1, "2026-01", List.of(categoria)))
        .when()
        .post("/api/orcamentos")
        .then()
        .statusCode(422)
        .body("type", equalTo("urn:economize:problem:NOME_ORCAMENTO_DUPLICADO"));
  }

  @Test
  void rejeitaCategoriaAlheiaInexistenteOuInativaEmNovaAssociacao() {
    var token = autenticar(email);
    var inativa = criarCategoria(email, "Antiga", false);
    var alheia = criarCategoria(outroEmail, "Alheia", true);

    for (var categoriaId : List.of(inativa, alheia, UUID.randomUUID())) {
      cadastrar(token, "Orcamento " + categoriaId, List.of(categoriaId))
          .statusCode(404)
          .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
    }
  }

  @Test
  void colapsaCategoriasDuplicadasEmUmaAssociacao() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Mercado", true);

    cadastrar(token, "Mercado do mes", List.of(categoria, categoria))
        .statusCode(201)
        .body("categorias", hasSize(1));
  }

  @Test
  void listaEConsultaSomenteOsOrcamentosDoUsuarioOrdenadosPorNome() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    String zeta = cadastrar(token, "zeta", List.of(categoria)).statusCode(201).extract().path("id");
    String alfa = cadastrar(token, "Alfa", List.of(categoria)).statusCode(201).extract().path("id");
    cadastrar(autenticar(outroEmail), "Privado", List.of(criarCategoria(outroEmail, "Outra", true)))
        .statusCode(201);

    given()
        .auth()
        .oauth2(token)
        .when()
        .get("/api/orcamentos")
        .then()
        .statusCode(200)
        .body("nome", equalTo(List.of("Alfa", "zeta")))
        .body("[0].categorias", hasSize(1))
        .body("[0].periodoReferencia", notNullValue());

    given()
        .auth()
        .oauth2(token)
        .when()
        .get("/api/orcamentos/{id}", alfa)
        .then()
        .statusCode(200)
        .body("id", equalTo(alfa))
        .body("nome", equalTo("Alfa"));

    given()
        .auth()
        .oauth2(autenticar(outroEmail))
        .when()
        .get("/api/orcamentos/{id}", zeta)
        .then()
        .statusCode(404)
        .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));

    given()
        .auth()
        .oauth2(token)
        .when()
        .get("/api/orcamentos/{id}", UUID.randomUUID())
        .then()
        .statusCode(404)
        .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
  }

  @Test
  void exigeAutenticacaoParaConsultarOrcamentos() {
    given().when().get("/api/orcamentos").then().statusCode(401);
  }

  @Test
  void listagemComMesApuraOPeriodoDesseMesIgnorandoOsOutros() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "120.00",
            MES.minusMonths(2).atDay(4),
            null)
        .statusCode(201);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "50.00",
            MES.minusMonths(1).atDay(4),
            null)
        .statusCode(201);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "PLANEJADA",
            "30.00",
            MES.minusMonths(1).atDay(10),
            null)
        .statusCode(201);
    cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES.minusMonths(3), List.of(restaurantes));

    var doisMesesAtras = listarOrcamentos(token, MES.minusMonths(2));
    assertEquals(
        MES.minusMonths(2).toString(),
        doisMesesAtras.getString("[0].periodoReferencia.mesInicial"));
    assertEquals(
        MES.minusMonths(2).toString(), doisMesesAtras.getString("[0].periodoReferencia.mesFinal"));
    assertReferenciaDaLista(doisMesesAtras, "120", "0", "380", false);

    var umMesAtras = listarOrcamentos(token, MES.minusMonths(1));
    assertEquals(
        MES.minusMonths(1).toString(), umMesAtras.getString("[0].periodoReferencia.mesInicial"));
    assertReferenciaDaLista(umMesAtras, "50", "30", "420", false);
  }

  @Test
  void listagemComMesFuturoUsaOPeriodoQueContemEsseMes() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    var futuro = MES.plusMonths(4);
    criarTransacao(
            token, conta, restaurantes, "DESPESA", "PLANEJADA", "60.00", futuro.atDay(3), null)
        .statusCode(201);
    cadastrarOrcamentoId(token, "Trimestre", "500.00", 3, MES, List.of(restaurantes));

    var lista = listarOrcamentos(token, futuro);

    // Trimestres a partir do mes atual: o periodo que contem MES+4 vai de MES+3 a MES+5.
    assertEquals(MES.plusMonths(3).toString(), lista.getString("[0].periodoReferencia.mesInicial"));
    assertEquals(MES.plusMonths(5).toString(), lista.getString("[0].periodoReferencia.mesFinal"));
    assertReferenciaDaLista(lista, "0", "60", "440", false);
  }

  @Test
  void listagemComMesAnteriorAoInicioDoOrcamentoUsaOPrimeiroPeriodo() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Viagens", true);
    cadastrarOrcamentoId(token, "Viagem", "2000.00", 2, MES.plusMonths(2), List.of(categoria));

    var lista = listarOrcamentos(token, MES);

    assertEquals(MES.plusMonths(2).toString(), lista.getString("[0].periodoReferencia.mesInicial"));
    assertEquals(MES.plusMonths(3).toString(), lista.getString("[0].periodoReferencia.mesFinal"));
  }

  @Test
  void listagemComMesMantemSomenteOsOrcamentosDoUsuarioAutenticado() {
    cadastrarOrcamentoId(
        autenticar(outroEmail),
        "Privado",
        "500.00",
        1,
        MES,
        List.of(criarCategoria(outroEmail, "Outra", true)));
    var token = autenticar(email);
    cadastrarOrcamentoId(
        token, "Meu", "500.00", 1, MES, List.of(criarCategoria(email, "Mercado", true)));

    assertEquals(List.of("Meu"), listarOrcamentos(token, MES).getList("nome"));
  }

  @Test
  void listagemRecusaMesForaDoFormatoAnoMes() {
    var token = autenticar(email);

    for (var valor : List.of("2026-13", "2026-1", "junho")) {
      given()
          .auth()
          .oauth2(token)
          .queryParam("mes", valor)
          .when()
          .get("/api/orcamentos")
          .then()
          .statusCode(400)
          .body("type", equalTo("urn:economize:problem:DADOS_INVALIDOS"));
    }
  }

  @Test
  void despesaEfetivadaCompoeRealizadoEDescontaDoDisponivel() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    var mercado = criarCategoria(email, "Mercado", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "120.00", MES.atDay(1), null)
        .statusCode(201);
    criarTransacao(token, conta, mercado, "DESPESA", "EFETIVADA", "99.00", MES.atDay(1), null)
        .statusCode(201);

    var criado =
        given()
            .auth()
            .oauth2(token)
            .contentType("application/json")
            .body(
                corpo(
                    "Jantares fora",
                    "500.00",
                    1,
                    MES.minusMonths(2).toString(),
                    List.of(restaurantes)))
            .when()
            .post("/api/orcamentos")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath();

    assertConsumo(criado, "120", "0", "380", false);
    assertConsumo(consultarOrcamento(token, criado.getString("id")), "120", "0", "380", false);
  }

  @Test
  void despesaPlanejadaPersistidaCompoePlanejado() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "PLANEJADA", "80.00", MES.atDay(15), null)
        .statusCode(201);

    var id = cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, id), "0", "80", "420", false);
  }

  @Test
  void receitasETransferenciasNaoEntramNoConsumo() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var outraConta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(token, conta, restaurantes, "RECEITA", "EFETIVADA", "300.00", MES.atDay(1), null)
        .statusCode(201);
    transferir(token, conta, outraConta, "EFETIVADA", "200.00", MES.atDay(1));

    var id = cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, id), "0", "0", "500", false);
  }

  @Test
  void despesasForaDoPeriodoOuDeOutrasCategoriasSaoIgnoradas() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    var mercado = criarCategoria(email, "Mercado", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "10.00", MES.atDay(1), null)
        .statusCode(201);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "50.00",
            MES.minusMonths(1).atDay(15),
            null)
        .statusCode(201);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "PLANEJADA",
            "60.00",
            MES.plusMonths(1).atDay(1),
            null)
        .statusCode(201);
    criarTransacao(token, conta, mercado, "DESPESA", "EFETIVADA", "70.00", MES.atDay(2), null)
        .statusCode(201);

    var id = cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, id), "10", "0", "490", false);
  }

  @Test
  void despesasDeSubcategoriasEntramNoConsumo() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var alimentacao = criarCategoria(email, "Alimentacao", true);
    var restaurantes = criarSubcategoria(email, "Restaurantes", alimentacao);
    var japonesa = criarSubcategoria(email, "Japonesa", restaurantes);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "40.00", MES.atDay(1), null)
        .statusCode(201);
    criarTransacao(token, conta, japonesa, "DESPESA", "PLANEJADA", "10.00", MES.atDay(2), null)
        .statusCode(201);

    var id = cadastrarOrcamentoId(token, "Alimentacao", "500.00", 1, MES, List.of(alimentacao));

    assertConsumo(consultarOrcamento(token, id), "40", "10", "450", false);
  }

  @Test
  void categoriaSelecionadaJuntoComDescendenteNaoContaEmDobro() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var alimentacao = criarCategoria(email, "Alimentacao", true);
    var restaurantes = criarSubcategoria(email, "Restaurantes", alimentacao);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "40.00", MES.atDay(1), null)
        .statusCode(201);

    var id =
        cadastrarOrcamentoId(
            token, "Alimentacao", "500.00", 1, MES, List.of(alimentacao, restaurantes));

    assertConsumo(consultarOrcamento(token, id), "40", "0", "460", false);
  }

  @Test
  void ocorrenciasRecorrentesVirtuaisCompoemPlanejadoDeCadaMesDoPeriodo() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "PLANEJADA",
            "50.00",
            MES.atDay(5),
            repeticao("MENSAL", "DIA_DO_MES", INDEFINIDO))
        .statusCode(201);

    var trimestral =
        cadastrarOrcamentoId(token, "Trimestre", "500.00", 3, MES, List.of(restaurantes));
    var mensal = cadastrarOrcamentoId(token, "Mes", "500.00", 1, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, trimestral), "0", "150", "350", false);
    assertConsumo(consultarOrcamento(token, mensal), "0", "50", "450", false);
  }

  @Test
  void parcelasVirtuaisCompoemPlanejadoDoPeriodo() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "PLANEJADA",
            "100.00",
            MES.atDay(5),
            repeticao("MENSAL", "DIA_DO_MES", parcelas(1, 3)))
        .statusCode(201);

    var mensal = cadastrarOrcamentoId(token, "Mes", "500.00", 1, MES, List.of(restaurantes));
    var trimestral =
        cadastrarOrcamentoId(token, "Trimestre", "500.00", 3, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, mensal), "0", "100", "400", false);
    assertConsumo(consultarOrcamento(token, trimestral), "0", "300", "200", false);
  }

  @Test
  void ocorrenciaSuprimidaNaoEntraNoConsumo() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "PLANEJADA",
            "50.00",
            MES.atDay(5),
            repeticao("MENSAL", "DIA_DO_MES", INDEFINIDO))
        .statusCode(201);
    var ocorrencia =
        consultarTransacoes(token, MES)
            .getString(
                "itens.find { it.dataFinanceira == '%s' }.chaveEdicao".formatted(MES.atDay(5)));
    var versao =
        consultarTransacoes(token, MES)
            .getString(
                "itens.find { it.dataFinanceira == '%s' }.versaoEdicao".formatted(MES.atDay(5)));
    given()
        .auth()
        .oauth2(token)
        .queryParam("versaoEdicao", versao)
        .queryParam("escopo", "SOMENTE_ESTA")
        .when()
        .delete("/api/transacoes/{chave}", ocorrencia)
        .then()
        .statusCode(204);

    var trimestral =
        cadastrarOrcamentoId(token, "Trimestre", "500.00", 3, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, trimestral), "0", "100", "400", false);
  }

  @Test
  void ocorrenciaEfetivadaNaoContaEmDobroComSuaVersaoVirtual() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "50.00",
            MES.atDay(1),
            repeticao("MENSAL", "DIA_DO_MES", INDEFINIDO))
        .statusCode(201);

    var mensal = cadastrarOrcamentoId(token, "Mes", "500.00", 1, MES, List.of(restaurantes));
    var trimestral =
        cadastrarOrcamentoId(token, "Trimestre", "500.00", 3, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, mensal), "50", "0", "450", false);
    assertConsumo(consultarOrcamento(token, trimestral), "50", "100", "350", false);
  }

  @Test
  void disponivelPodeSerNegativoEExcedidoSoAcimaDoLimite() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "150.00", MES.atDay(1), null)
        .statusCode(201);

    var estourado =
        cadastrarOrcamentoId(token, "Estourado", "100.00", 1, MES, List.of(restaurantes));
    var noLimite =
        cadastrarOrcamentoId(token, "No limite", "150.00", 1, MES, List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, estourado), "150", "0", "-50", true);
    assertConsumo(consultarOrcamento(token, noLimite), "150", "0", "0", false);
  }

  @Test
  void orcamentoFuturoApuraOConsumoDoSeuPrimeiroPeriodo() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "5.00", MES.atDay(1), null)
        .statusCode(201);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "PLANEJADA",
            "20.00",
            MES.plusMonths(1).atDay(3),
            null)
        .statusCode(201);

    var id =
        cadastrarOrcamentoId(
            token, "Futuro", "500.00", 1, MES.plusMonths(1), List.of(restaurantes));

    assertConsumo(consultarOrcamento(token, id), "0", "20", "480", false);
  }

  @Test
  void listagemApuraOConsumoDeCadaOrcamentoComSeusProprios() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    var mercado = criarCategoria(email, "Mercado", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "30.00", MES.atDay(1), null)
        .statusCode(201);
    criarTransacao(token, conta, mercado, "DESPESA", "PLANEJADA", "70.00", MES.atDay(10), null)
        .statusCode(201);
    cadastrarOrcamentoId(token, "Restaurantes do mes", "100.00", 1, MES, List.of(restaurantes));
    cadastrarOrcamentoId(token, "Mercado do mes", "100.00", 1, MES, List.of(mercado));

    var lista =
        given()
            .auth()
            .oauth2(token)
            .when()
            .get("/api/orcamentos")
            .then()
            .statusCode(200)
            .extract()
            .jsonPath();

    assertDinheiro(
        lista.getString("find { it.nome == 'Restaurantes do mes' }.periodoReferencia.realizado"),
        "30");
    assertDinheiro(
        lista.getString("find { it.nome == 'Mercado do mes' }.periodoReferencia.planejado"), "70");
    assertDinheiro(
        lista.getString("find { it.nome == 'Mercado do mes' }.periodoReferencia.disponivel"), "30");
  }

  @Test
  void editaTodosOsDadosDoOrcamentoERecalculaOConsumo() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    var delivery = criarCategoria(email, "Delivery", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "120.00", MES.atDay(1), null)
        .statusCode(201);
    criarTransacao(token, conta, delivery, "DESPESA", "PLANEJADA", "30.00", MES.atDay(2), null)
        .statusCode(201);
    var id =
        cadastrarOrcamentoId(
            token, "Jantares", "500.00", 3, MES.minusMonths(4), List.of(restaurantes));

    editar(token, id, "  Entregas  ", "300.00", 1, MES.toString(), List.of(delivery))
        .statusCode(200)
        .body("id", equalTo(id))
        .body("nome", equalTo("Entregas"))
        .body("mesesPorPeriodo", equalTo(1))
        .body("mesInicial", equalTo(MES.toString()))
        .body("categorias", hasSize(1))
        .body("categorias[0].id", equalTo(delivery.toString()))
        .body("periodoReferencia.mesInicial", equalTo(MES.toString()))
        .body("periodoReferencia.mesFinal", equalTo(MES.toString()));

    assertConsumo(consultarOrcamento(token, id), "0", "30", "270", false);
  }

  @Test
  void rejeitaEdicaoComCamposInvalidosComoNoCadastro() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Mercado", true);
    var id = cadastrarOrcamentoId(token, "Mercado", "500.00", 1, MES, List.of(categoria));

    editarInvalido(token, id, corpo(" ", "500.00", 1, "2026-01", List.of(categoria)));
    editarInvalido(token, id, corpo("Mercado", "0", 1, "2026-01", List.of(categoria)));
    editarInvalido(token, id, corpo("Mercado", "500.00", 0, "2026-01", List.of(categoria)));
    editarInvalido(token, id, corpo("Mercado", "500.00", 13, "2026-01", List.of(categoria)));
    editarInvalido(token, id, corpo("Mercado", "500.00", 1, "2026-13", List.of(categoria)));
    editarInvalido(token, id, corpo("Mercado", "500.00", 1, "2026-01", List.of()));
  }

  @Test
  void rejeitaNomeDeOutroOrcamentoSemDiferenciarCaixaMasAceitaOProprioNome() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    cadastrarOrcamentoId(token, "Alfa", "500.00", 1, MES, List.of(categoria));
    var beta = cadastrarOrcamentoId(token, "Beta", "500.00", 1, MES, List.of(categoria));

    editar(token, beta, " ALFA ", "500.00", 1, MES.toString(), List.of(categoria))
        .statusCode(422)
        .body("type", equalTo("urn:economize:problem:NOME_ORCAMENTO_DUPLICADO"));

    editar(token, beta, "  beta  ", "400.00", 1, MES.toString(), List.of(categoria))
        .statusCode(200)
        .body("nome", equalTo("beta"));
  }

  @Test
  void mantemCategoriaJaAssociadaMesmoInativadaMasRecusaNovaCategoriaInativaOuAlheia() {
    var token = autenticar(email);
    var antiga = criarCategoria(email, "Antiga", true);
    var nova = criarCategoria(email, "Nova", true);
    var inativa = criarCategoria(email, "Inativa", false);
    var alheia = criarCategoria(outroEmail, "Alheia", true);
    var id = cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES, List.of(antiga));
    inativarCategoria(antiga);

    editar(token, id, "Jantares", "450.00", 1, MES.toString(), List.of(antiga, nova))
        .statusCode(200)
        .body("categorias", hasSize(2))
        .body("categorias.find { it.id == '%s' }.ativo".formatted(antiga), equalTo(false));

    for (var categoriaId : List.of(inativa, alheia, UUID.randomUUID())) {
      editar(token, id, "Jantares", "450.00", 1, MES.toString(), List.of(antiga, categoriaId))
          .statusCode(404)
          .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
    }

    var consultado = consultarOrcamento(token, id);
    assertEquals(2, consultado.getList("categorias").size());
    assertEquals("Jantares", consultado.getString("nome"));
  }

  @Test
  void excluiOrcamentoSemAlterarSuasTransacoes() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(token, conta, restaurantes, "DESPESA", "EFETIVADA", "40.00", MES.atDay(1), null)
        .statusCode(201);
    var id = cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES, List.of(restaurantes));

    given().auth().oauth2(token).when().delete("/api/orcamentos/{id}", id).then().statusCode(204);

    given()
        .auth()
        .oauth2(token)
        .when()
        .get("/api/orcamentos/{id}", id)
        .then()
        .statusCode(404)
        .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
    given()
        .auth()
        .oauth2(token)
        .when()
        .get("/api/orcamentos")
        .then()
        .statusCode(200)
        .body("size()", equalTo(0));
    assertEquals(1, consultarTransacoes(token, MES).getList("itens").size());
  }

  @Test
  void isolaEdicaoEExclusaoDeOrcamentoAlheioOuInexistente() {
    var tokenOutro = autenticar(outroEmail);
    var alheio =
        cadastrarOrcamentoId(
            tokenOutro,
            "Privado",
            "500.00",
            1,
            MES,
            List.of(criarCategoria(outroEmail, "Outra", true)));
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Mercado", true);

    for (var orcamentoId : List.of(alheio, UUID.randomUUID().toString())) {
      editar(token, orcamentoId, "Invadido", "1.00", 1, MES.toString(), List.of(categoria))
          .statusCode(404)
          .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
      given()
          .auth()
          .oauth2(token)
          .when()
          .delete("/api/orcamentos/{id}", orcamentoId)
          .then()
          .statusCode(404)
          .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
    }

    given()
        .auth()
        .oauth2(tokenOutro)
        .when()
        .get("/api/orcamentos/{id}", alheio)
        .then()
        .statusCode(200)
        .body("nome", equalTo("Privado"));
  }

  @Test
  void exigeAutenticacaoParaEditarEExcluirOrcamentos() {
    var id = UUID.randomUUID();
    given()
        .contentType("application/json")
        .body(corpo("Mercado", "500.00", 1, "2026-01", List.of(UUID.randomUUID())))
        .when()
        .put("/api/orcamentos/{id}", id)
        .then()
        .statusCode(401);
    given().when().delete("/api/orcamentos/{id}", id).then().statusCode(401);
  }

  @Test
  void usuarioInativoNaoEditaOrcamento() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Mercado", true);
    var id = cadastrarOrcamentoId(token, "Mercado", "500.00", 1, MES, List.of(categoria));
    inativarUsuario(email);

    editar(token, id, "Mercado", "600.00", 1, MES.toString(), List.of(categoria))
        .statusCode(404)
        .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
  }

  @Test
  void consultaPeriodosUsaSeisPeriodosAteOMesAtualPorPadrao() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    var id =
        cadastrarOrcamentoId(
            token, "Jantares", "500.00", 1, MES.minusMonths(10), List.of(categoria));

    var periodos = consultarPeriodos(token, id, null, null);

    assertEquals(6, periodos.getList("").size());
    assertEquals(MES.minusMonths(5).toString(), periodos.getString("[0].mesInicial"));
    assertEquals(MES.toString(), periodos.getString("[5].mesFinal"));
  }

  @Test
  void historicoApuraRealizadoEPlanejadoDeCadaPeriodoEmOrdemCronologica() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "700.00",
            MES.minusMonths(2).atDay(3),
            null)
        .statusCode(201);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "100.00",
            MES.minusMonths(1).atDay(10),
            null)
        .statusCode(201);
    criarTransacao(token, conta, restaurantes, "DESPESA", "PLANEJADA", "40.00", MES.atDay(5), null)
        .statusCode(201);
    var id =
        cadastrarOrcamentoId(
            token, "Jantares", "500.00", 1, MES.minusMonths(5), List.of(restaurantes));

    var periodos = consultarPeriodos(token, id, MES, 3);

    assertEquals(3, periodos.getList("").size());
    assertEquals(MES.minusMonths(2).toString(), periodos.getString("[0].mesInicial"));
    assertEquals(MES.toString(), periodos.getString("[2].mesFinal"));
    assertPeriodoConsumo(periodos, 0, "700", "0", "700", "-200", true);
    assertPeriodoConsumo(periodos, 1, "100", "0", "100", "400", false);
    assertPeriodoConsumo(periodos, 2, "0", "40", "40", "460", false);
  }

  @Test
  void historicoRecalculaRetroativamenteAoEditarPeriodicidadeOuCategorias() {
    var token = autenticar(email);
    var conta = criarConta(email);
    var restaurantes = criarCategoria(email, "Restaurantes", true);
    var delivery = criarCategoria(email, "Delivery", true);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "120.00",
            MES.minusMonths(2).atDay(4),
            null)
        .statusCode(201);
    criarTransacao(
            token,
            conta,
            restaurantes,
            "DESPESA",
            "EFETIVADA",
            "50.00",
            MES.minusMonths(1).atDay(4),
            null)
        .statusCode(201);
    var id =
        cadastrarOrcamentoId(
            token, "Jantares", "500.00", 1, MES.minusMonths(3), List.of(restaurantes));
    assertPeriodoConsumo(
        consultarPeriodos(token, id, MES.minusMonths(1), 1), 0, "50", "0", "50", "450", false);

    editar(token, id, "Jantares", "500.00", 3, MES.minusMonths(3).toString(), List.of(restaurantes))
        .statusCode(200);
    assertPeriodoConsumo(
        consultarPeriodos(token, id, MES.minusMonths(1), 1), 0, "170", "0", "170", "330", false);

    editar(token, id, "Jantares", "500.00", 3, MES.minusMonths(3).toString(), List.of(delivery))
        .statusCode(200);
    assertPeriodoConsumo(
        consultarPeriodos(token, id, MES.minusMonths(1), 1), 0, "0", "0", "0", "500", false);
  }

  @Test
  void historicoComAteAnteriorAoMesInicialRetornaListaVazia() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    var id =
        cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES.plusMonths(1), List.of(categoria));

    assertEquals(0, consultarPeriodos(token, id, MES, 6).getList("").size());
  }

  @Test
  void historicoCortaPeriodosAnterioresAoMesInicial() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    var id =
        cadastrarOrcamentoId(
            token, "Jantares", "500.00", 3, MES.minusMonths(1), List.of(categoria));

    var periodos = consultarPeriodos(token, id, MES, 6);

    assertEquals(1, periodos.getList("").size());
    assertEquals(MES.minusMonths(1).toString(), periodos.getString("[0].mesInicial"));
    assertEquals(MES.plusMonths(1).toString(), periodos.getString("[0].mesFinal"));
  }

  @Test
  void historicoRecusaQuantidadeOuAteInvalidosComErroDeValidacao() {
    var token = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    var id = cadastrarOrcamentoId(token, "Jantares", "500.00", 1, MES, List.of(categoria));

    periodosInvalidos(token, id, "quantidade", "0");
    periodosInvalidos(token, id, "quantidade", "13");
    periodosInvalidos(token, id, "quantidade", "seis");
    periodosInvalidos(token, id, "ate", "2026-13");
    periodosInvalidos(token, id, "ate", "2026-1");
  }

  @Test
  void isolaConsultaDePeriodosDeOrcamentoAlheioOuInexistenteEExigeAutenticacao() {
    var tokenDono = autenticar(email);
    var categoria = criarCategoria(email, "Restaurantes", true);
    var id = cadastrarOrcamentoId(tokenDono, "Jantares", "500.00", 1, MES, List.of(categoria));
    var tokenOutro = autenticar(outroEmail);

    given()
        .auth()
        .oauth2(tokenOutro)
        .when()
        .get("/api/orcamentos/{id}/periodos", id)
        .then()
        .statusCode(404)
        .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
    given()
        .auth()
        .oauth2(tokenDono)
        .when()
        .get("/api/orcamentos/{id}/periodos", UUID.randomUUID())
        .then()
        .statusCode(404)
        .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
    given().when().get("/api/orcamentos/{id}/periodos", id).then().statusCode(401);
  }

  private JsonPath listarOrcamentos(String token, YearMonth mes) {
    return given()
        .auth()
        .oauth2(token)
        .queryParam("mes", mes.toString())
        .when()
        .get("/api/orcamentos")
        .then()
        .statusCode(200)
        .extract()
        .jsonPath();
  }

  /** Confere o consumo do Periodo de referencia do primeiro Orcamento de uma listagem. */
  private static void assertReferenciaDaLista(
      JsonPath json, String realizado, String planejado, String disponivel, boolean excedido) {
    assertDinheiro(json.getString("[0].periodoReferencia.realizado"), realizado);
    assertDinheiro(json.getString("[0].periodoReferencia.planejado"), planejado);
    assertDinheiro(json.getString("[0].periodoReferencia.disponivel"), disponivel);
    assertEquals(excedido, json.getBoolean("[0].periodoReferencia.excedido"));
  }

  private io.restassured.response.ValidatableResponse editar(
      String token,
      String id,
      String nome,
      String limite,
      int meses,
      String mesInicial,
      List<UUID> categorias) {
    return given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(corpo(nome, limite, meses, mesInicial, categorias))
        .when()
        .put("/api/orcamentos/{id}", id)
        .then();
  }

  private JsonPath consultarPeriodos(String token, String id, YearMonth ate, Integer quantidade) {
    var requisicao = given().auth().oauth2(token);
    if (ate != null) {
      requisicao.queryParam("ate", ate.toString());
    }
    if (quantidade != null) {
      requisicao.queryParam("quantidade", quantidade);
    }
    return requisicao
        .when()
        .get("/api/orcamentos/{id}/periodos", id)
        .then()
        .statusCode(200)
        .extract()
        .jsonPath();
  }

  private void periodosInvalidos(String token, String id, String parametro, String valor) {
    given()
        .auth()
        .oauth2(token)
        .queryParam(parametro, valor)
        .when()
        .get("/api/orcamentos/{id}/periodos", id)
        .then()
        .statusCode(400)
        .body("type", equalTo("urn:economize:problem:DADOS_INVALIDOS"));
  }

  private static void assertPeriodoConsumo(
      JsonPath json,
      int indice,
      String realizado,
      String planejado,
      String consumido,
      String disponivel,
      boolean excedido) {
    var prefixo = "[%d].".formatted(indice);
    assertDinheiro(json.getString(prefixo + "realizado"), realizado);
    assertDinheiro(json.getString(prefixo + "planejado"), planejado);
    assertDinheiro(json.getString(prefixo + "consumido"), consumido);
    assertDinheiro(json.getString(prefixo + "disponivel"), disponivel);
    assertEquals(excedido, json.getBoolean(prefixo + "excedido"));
  }

  private void editarInvalido(String token, String id, String corpo) {
    given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(corpo)
        .when()
        .put("/api/orcamentos/{id}", id)
        .then()
        .statusCode(400)
        .body("type", equalTo("urn:economize:problem:DADOS_INVALIDOS"));
  }

  private void inativarCategoria(UUID categoriaId) {
    QuarkusTransaction.requiringNew()
        .run(
            () -> {
              var categoria = categoriaRepository.findById(categoriaId);
              categoria.setAtivo(false);
            });
  }

  private void inativarUsuario(String emailUsuario) {
    QuarkusTransaction.requiringNew()
        .run(
            () -> {
              var usuario = usuarioRepository.buscarPorEmail(emailUsuario).orElseThrow();
              usuario.setAtivo(false);
            });
  }

  private io.restassured.response.ValidatableResponse cadastrar(
      String token, String nome, List<UUID> categoriaIds) {
    return given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(corpo(nome, "500.00", 1, "2026-01", categoriaIds))
        .when()
        .post("/api/orcamentos")
        .then();
  }

  private void cadastrarInvalido(String token, String corpo) {
    given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(corpo)
        .when()
        .post("/api/orcamentos")
        .then()
        .statusCode(400)
        .body("type", equalTo("urn:economize:problem:DADOS_INVALIDOS"));
  }

  private static String corpo(
      String nome,
      String valorLimite,
      int mesesPorPeriodo,
      String mesInicial,
      List<UUID> categorias) {
    var ids =
        categorias.stream().map(id -> "\"" + id + "\"").reduce((a, b) -> a + "," + b).orElse("");
    return """
    {
      "nome":"%s",
      "valorLimite":%s,
      "mesesPorPeriodo":%d,
      "mesInicial":"%s",
      "categoriaIds":[%s]
    }
    """
        .formatted(nome, valorLimite, mesesPorPeriodo, mesInicial, ids);
  }

  private static void assertDinheiro(String valor, String esperado) {
    assertEquals(0, new BigDecimal(valor).compareTo(new BigDecimal(esperado)), valor);
  }

  /** Confere o consumo do Periodo de referencia de um Orcamento (ou de uma resposta dele). */
  private static void assertConsumo(
      JsonPath json, String realizado, String planejado, String disponivel, boolean excedido) {
    assertDinheiro(json.getString("periodoReferencia.realizado"), realizado);
    assertDinheiro(json.getString("periodoReferencia.planejado"), planejado);
    assertDinheiro(
        json.getString("periodoReferencia.consumido"),
        new BigDecimal(realizado).add(new BigDecimal(planejado)).toPlainString());
    assertDinheiro(json.getString("periodoReferencia.disponivel"), disponivel);
    assertEquals(excedido, json.getBoolean("periodoReferencia.excedido"));
  }

  private String cadastrarOrcamentoId(
      String token,
      String nome,
      String limite,
      int meses,
      YearMonth mesInicial,
      List<UUID> categorias) {
    return given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(corpo(nome, limite, meses, mesInicial.toString(), categorias))
        .when()
        .post("/api/orcamentos")
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  private JsonPath consultarOrcamento(String token, String id) {
    return given()
        .auth()
        .oauth2(token)
        .when()
        .get("/api/orcamentos/{id}", id)
        .then()
        .statusCode(200)
        .extract()
        .jsonPath();
  }

  private JsonPath consultarTransacoes(String token, YearMonth mes) {
    return given()
        .auth()
        .oauth2(token)
        .queryParam("inicio", mes.toString())
        .queryParam("fim", mes.toString())
        .when()
        .get("/api/transacoes")
        .then()
        .statusCode(200)
        .extract()
        .jsonPath();
  }

  private UUID criarConta(String emailDono) {
    return QuarkusTransaction.requiringNew()
        .call(
            () -> {
              var usuario = usuarioRepository.buscarPorEmail(emailDono).orElseThrow();
              var conta = new ContaFinanceira();
              conta.setUsuario(usuario);
              conta.setNome("Conta " + UUID.randomUUID());
              conta.setMoeda("BRL");
              conta.setSaldoInicial(BigDecimal.ZERO);
              conta.setDataSaldoInicial(LocalDate.of(2020, 1, 1));
              contaRepository.persist(conta);
              return conta.getId();
            });
  }

  private UUID criarSubcategoria(String emailDono, String nome, UUID categoriaPaiId) {
    return QuarkusTransaction.requiringNew()
        .call(
            () -> {
              var usuario = usuarioRepository.buscarPorEmail(emailDono).orElseThrow();
              var categoria = new Categoria();
              categoria.setUsuario(usuario);
              categoria.setCategoriaPai(categoriaRepository.findById(categoriaPaiId));
              categoria.setNome(nome);
              categoria.setAtivo(true);
              categoriaRepository.persist(categoria);
              return categoria.getId();
            });
  }

  private ValidatableResponse criarTransacao(
      String token,
      UUID contaId,
      UUID categoriaId,
      String tipo,
      String situacao,
      String valor,
      LocalDate dataFinanceira,
      String repeticao) {
    return given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(
            """
            {"tipo":"%s","contaId":"%s","categoriaId":"%s","descricao":"Lancamento de teste",
             "observacoes":null,"valor":%s,"dataFinanceira":"%s","situacao":"%s",
             "repeticao":%s}
            """
                .formatted(
                    tipo,
                    contaId,
                    categoriaId,
                    valor,
                    dataFinanceira,
                    situacao,
                    repeticao == null ? "null" : repeticao))
        .when()
        .post("/api/transacoes")
        .then();
  }

  private void transferir(
      String token, UUID origem, UUID destino, String situacao, String valor, LocalDate data) {
    given()
        .auth()
        .oauth2(token)
        .contentType("application/json")
        .body(
            """
            {"contaOrigemId":"%s","contaDestinoId":"%s","situacao":"%s","descricao":"Reserva",
             "observacoes":null,"valor":%s,"dataFinanceira":"%s"}
            """
                .formatted(origem, destino, situacao, valor, data))
        .when()
        .post("/api/transferencias")
        .then()
        .statusCode(201);
  }

  private static String repeticao(String frequencia, String ancoragem, String termino) {
    return """
    {"frequencia":"%s","intervalo":1,"ancoragem":"%s","termino":%s}
    """
        .formatted(frequencia, ancoragem, termino);
  }

  private static String parcelas(int numeroPrimeiraParcela, int totalParcelas) {
    return "{\"tipo\":\"PARCELAS\",\"numeroPrimeiraParcela\":%d,\"totalParcelas\":%d}"
        .formatted(numeroPrimeiraParcela, totalParcelas);
  }

  void criarUsuario(String emailUsuario, String nome) {
    criarUsuario(emailUsuario, nome, FUSO.getId());
  }

  void criarUsuario(String emailUsuario, String nome, String timezone) {
    QuarkusTransaction.requiringNew()
        .run(
            () -> {
              var usuario = new Usuario();
              usuario.setNome(nome);
              usuario.setEmail(emailUsuario);
              usuario.setSenhaHash(
                  Argon2Factory.create().hash(2, 19_456, 1, "senha-segura".toCharArray()));
              usuario.setTimezone(timezone);
              usuario.setAtivo(true);
              usuarioRepository.persist(usuario);
            });
  }

  UUID criarCategoria(String emailDono, String nome, boolean ativa) {
    return QuarkusTransaction.requiringNew()
        .call(
            () -> {
              var usuario = usuarioRepository.buscarPorEmail(emailDono).orElseThrow();
              var categoria = new Categoria();
              categoria.setUsuario(usuario);
              categoria.setNome(nome);
              categoria.setAtivo(ativa);
              categoriaRepository.persist(categoria);
              return categoria.getId();
            });
  }

  private String autenticar(String emailUsuario) {
    return given()
        .contentType("application/json")
        .body(
            """
            {"email":"%s","senha":"senha-segura"}
            """
                .formatted(emailUsuario))
        .when()
        .post("/api/autenticacao/login")
        .then()
        .statusCode(200)
        .extract()
        .response()
        .getCookie("economize_token");
  }
}
