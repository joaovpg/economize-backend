package com.joaovpg.economize.categoria.mcp.dto;

import java.util.List;
import java.util.UUID;

public record ListagemCategoriasResposta(List<CategoriaResposta> categorias) {

  public record CategoriaResposta(UUID id, String nome, UUID categoriaPaiId, boolean ativo) {}
}
