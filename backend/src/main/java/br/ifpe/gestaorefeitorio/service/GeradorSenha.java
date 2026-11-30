package br.ifpe.gestaorefeitorio.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Senha das contas locais gerada pelo sistema (#462): assim nem o ADMIN que cadastra conhece a senha.
 * 16 caracteres em 57 símbolos dão cerca de 93 bits de entropia, bem dentro do limite de 72 bytes do BCrypt.
 */
@Component
public class GeradorSenha {

    // Sem 0/O, 1/l/I: a senha é lida no e-mail e digitada à mão no tablet da cozinha.
    static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    static final int TAMANHO = 16;

    private final SecureRandom aleatorio = new SecureRandom();

    public String gerar() {
        StringBuilder senha = new StringBuilder(TAMANHO);
        for (int i = 0; i < TAMANHO; i++) {
            senha.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
        }
        return senha.toString();
    }
}
