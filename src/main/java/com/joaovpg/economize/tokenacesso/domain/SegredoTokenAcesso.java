package com.joaovpg.economize.tokenacesso.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

public final class SegredoTokenAcesso {
  public static final String PREFIXO = "economize_pat_";
  private static final int BYTES_ALEATORIOS = 32;
  private static final int TAMANHO_FINAL = 4;
  private static final SecureRandom ALEATORIO = new SecureRandom();

  private SegredoTokenAcesso() {}

  public static SegredoGerado gerar() {
    var bytes = new byte[BYTES_ALEATORIOS];
    ALEATORIO.nextBytes(bytes);
    var valor = PREFIXO + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    return new SegredoGerado(valor, hashDe(valor), valor.substring(valor.length() - TAMANHO_FINAL));
  }

  /** SHA-256 em hexadecimal minusculo. Dispensa hash lento: o segredo tem 256 bits de entropia. */
  public static String hashDe(String segredo) {
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(segredo.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 indisponivel na JVM", exception);
    }
  }

  public record SegredoGerado(String valor, String hash, String finalToken) {
    @Override
    public String toString() {
      return "SegredoGerado[hash=" + hash + ", finalToken=" + finalToken + "]";
    }
  }
}
