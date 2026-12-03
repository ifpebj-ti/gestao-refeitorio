package br.ifpe.gestaorefeitorio.controller;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class IpClienteTest {

    private static MockHttpServletRequest requisicao(String remoteAddr, String xRealIp) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (xRealIp != null) {
            request.addHeader(IpCliente.CABECALHO, xRealIp);
        }
        return request;
    }

    @Test
    void deveUsarOIpRepassadoPeloNginxNaRedeInterna() {
        assertThat(IpCliente.de(requisicao("172.18.0.5", "200.10.20.30"))).isEqualTo("200.10.20.30");
        assertThat(IpCliente.de(requisicao("10.0.0.2", " 200.10.20.30 "))).isEqualTo("200.10.20.30");
        assertThat(IpCliente.de(requisicao("127.0.0.1", "200.10.20.30"))).isEqualTo("200.10.20.30");
    }

    // Vindo de fora, o cabeçalho é escolhido pelo próprio cliente e não pode decidir o bloqueio.
    @Test
    void deveIgnorarOCabecalhoQuandoAConexaoVemDeFora() {
        assertThat(IpCliente.de(requisicao("200.10.20.30", "10.9.9.9"))).isEqualTo("200.10.20.30");
    }

    @Test
    void semCabecalhoDeveUsarOEnderecoDaConexao() {
        assertThat(IpCliente.de(requisicao("172.18.0.5", null))).isEqualTo("172.18.0.5");
        assertThat(IpCliente.de(requisicao("172.18.0.5", "  "))).isEqualTo("172.18.0.5");
    }

    @Test
    void enderecoDaConexaoQueNaoEIpNaoEConfiavel() {
        assertThat(IpCliente.de(requisicao("proxy.interno", "200.10.20.30"))).isEqualTo("proxy.interno");
    }

    // Sem o endereço da conexão não há como saber se veio do proxy: o cabeçalho não é aceito.
    @Test
    void semEnderecoDaConexaoNaoConfiaNoCabecalho() {
        assertThat(IpCliente.de(requisicao(null, "200.10.20.30"))).isNull();
    }
}
