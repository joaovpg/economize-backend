package com.joaovpg.economize.tokenacesso.application;

import com.joaovpg.economize.shared.exception.RecursoNaoEncontradoException;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import com.joaovpg.economize.tokenacesso.domain.EscopoTokenAcesso;
import java.util.LinkedHashSet;
import java.util.List;

final class TokenAcessoValidacao {
  static final int TAMANHO_MAXIMO_NOME = 120;
  static final int DIAS_VALIDADE_PADRAO = 90;
  static final int DIAS_VALIDADE_MINIMO = 1;
  static final int DIAS_VALIDADE_MAXIMO = 365;

  private TokenAcessoValidacao() {}

  static String nome(String nome) {
    if (nome == null || nome.isBlank() || nome.strip().length() > TAMANHO_MAXIMO_NOME) {
      throw new ValidacaoException("nome", "Nome do token deve ter de 1 a 120 caracteres");
    }
    return nome.strip();
  }

  static int diasValidade(Integer dias) {
    if (dias == null) {
      return DIAS_VALIDADE_PADRAO;
    }
    if (dias < DIAS_VALIDADE_MINIMO || dias > DIAS_VALIDADE_MAXIMO) {
      throw new ValidacaoException(
          "diasValidade",
          "Dias de validade deve estar entre %d e %d"
              .formatted(DIAS_VALIDADE_MINIMO, DIAS_VALIDADE_MAXIMO));
    }
    return dias;
  }

  /**
   * Escopos informados sem repeticao. Ausentes assumem o escopo de leitura; lista vazia ou
   * desconhecida e invalida.
   */
  static List<EscopoTokenAcesso> escopos(List<String> valores) {
    if (valores == null) {
      return List.of(EscopoTokenAcesso.FINANCAS_LEITURA);
    }
    if (valores.isEmpty()) {
      throw new ValidacaoException("escopos", "Informe ao menos um escopo");
    }
    var escopos = new LinkedHashSet<EscopoTokenAcesso>();
    for (var valor : valores) {
      escopos.add(
          EscopoTokenAcesso.porValor(valor)
              .orElseThrow(() -> new ValidacaoException("escopos", "Escopo desconhecido")));
    }
    return List.copyOf(escopos);
  }

  static RecursoNaoEncontradoException usuarioNaoEncontrado() {
    return new RecursoNaoEncontradoException("RECURSO_NAO_ENCONTRADO", "Usuario nao encontrado");
  }

  static RecursoNaoEncontradoException tokenNaoEncontrado() {
    return new RecursoNaoEncontradoException(
        "RECURSO_NAO_ENCONTRADO", "Token de acesso nao encontrado");
  }
}
