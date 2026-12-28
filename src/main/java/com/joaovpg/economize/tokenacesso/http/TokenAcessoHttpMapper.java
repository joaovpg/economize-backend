package com.joaovpg.economize.tokenacesso.http;

import com.joaovpg.economize.tokenacesso.application.CriarTokenAcesso;
import com.joaovpg.economize.tokenacesso.application.TokenAcessoResultado;
import com.joaovpg.economize.tokenacesso.domain.EscopoTokenAcesso;
import com.joaovpg.economize.tokenacesso.http.dto.request.CriarTokenAcessoRequest;
import com.joaovpg.economize.tokenacesso.http.dto.response.CriacaoTokenAcessoResponse;
import com.joaovpg.economize.tokenacesso.http.dto.response.TokenAcessoResponse;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.CDI)
interface TokenAcessoHttpMapper {
  CriarTokenAcesso.Comando toCommand(UUID usuarioId, CriarTokenAcessoRequest request);

  @Mapping(target = "token", source = "segredo")
  CriacaoTokenAcessoResponse toResponse(TokenAcessoResultado resultado, String segredo);

  TokenAcessoResponse toResponse(TokenAcessoResultado resultado);

  default String toValor(EscopoTokenAcesso escopo) {
    return escopo.valor();
  }
}
