package br.ifpe.gestaorefeitorio.controller;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * IP de quem fez a requisição, para o bloqueio de login por IP (#507).
 * Em produção o backend só é alcançado pelo Nginx, na rede interna do Docker, e o Nginx grava o IP real em
 * X-Real-IP, sobrescrevendo o que o cliente mandar. O cabeçalho só é aceito quando a conexão vem de um endereço
 * interno (loopback ou rede privada): vindo de fora, ele seria escolhido pelo próprio cliente, que escaparia do
 * bloqueio trocando o valor a cada tentativa.
 */
final class IpCliente {

    static final String CABECALHO = "X-Real-IP";

    private IpCliente() {
    }

    static String de(HttpServletRequest request) {
        String conexao = request.getRemoteAddr();
        String informado = request.getHeader(CABECALHO);
        if (informado != null && !informado.isBlank() && vemDeProxyConfiavel(conexao)) {
            return informado.trim();
        }
        return conexao;
    }

    private static boolean vemDeProxyConfiavel(String endereco) {
        // Só dígitos, pontos, dois-pontos e hexadecimais, ou seja, um IP literal: assim o getByName nunca
        // faz consulta de DNS.
        if (endereco == null || !endereco.matches("[0-9a-fA-F.:]+")) {
            return false;
        }
        try {
            InetAddress ip = InetAddress.getByName(endereco);
            return ip.isLoopbackAddress() || ip.isSiteLocalAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
