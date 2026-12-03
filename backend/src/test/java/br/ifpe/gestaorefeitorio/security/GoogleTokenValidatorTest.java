package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.exception.TokenGoogleInvalidoException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.security.GeneralSecurityException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Nenhum teste chama o Google: o verificador é mockado, ou o token é recusado antes de qualquer rede. */
class GoogleTokenValidatorTest {

    private final GoogleTokenValidator validador = new GoogleTokenValidator();
    private final GoogleIdTokenVerifier verificador = mock(GoogleIdTokenVerifier.class);

    private void usarVerificadorMockado() {
        ReflectionTestUtils.setField(validador, "verifier", verificador);
    }

    @Test
    void deveDevolverOPayloadDoTokenVerificado() throws Exception {
        usarVerificadorMockado();
        GoogleIdToken token = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload().setEmail("nutri@ifpe.edu.br");
        when(token.getPayload()).thenReturn(payload);
        when(verificador.verify("token-valido")).thenReturn(token);

        assertThat(validador.validar("token-valido").getEmail()).isEqualTo("nutri@ifpe.edu.br");
    }

    // O verificador devolve null para assinatura, audiência ou expiração que não conferem.
    @Test
    void deveRecusarTokenQueOGoogleNaoConfirma() throws Exception {
        usarVerificadorMockado();
        when(verificador.verify("token-falso")).thenReturn(null);

        assertThatThrownBy(() -> validador.validar("token-falso")).isInstanceOf(TokenGoogleInvalidoException.class);
    }

    @Test
    void deveRecusarQuandoAVerificacaoFalha() throws Exception {
        usarVerificadorMockado();
        when(verificador.verify("sem-rede")).thenThrow(new IOException("sem conexão com o Google"));
        when(verificador.verify("chave-invalida")).thenThrow(new GeneralSecurityException("certificado"));

        assertThatThrownBy(() -> validador.validar("sem-rede")).isInstanceOf(TokenGoogleInvalidoException.class);
        assertThatThrownBy(() -> validador.validar("chave-invalida")).isInstanceOf(TokenGoogleInvalidoException.class);
    }

    // Sem verificador mockado, o real é criado na primeira chamada e reaproveitado. Um texto que não é JWT
    // é recusado na leitura do token, antes de buscar os certificados do Google.
    @Test
    void deveCriarOVerificadorUmaVezSoERecusarTextoQueNaoEJwt() {
        ReflectionTestUtils.setField(validador, "clientId", "client-id-de-teste");

        assertThatThrownBy(() -> validador.validar("nao-e-um-jwt")).isInstanceOf(TokenGoogleInvalidoException.class);
        Object criado = ReflectionTestUtils.getField(validador, "verifier");
        assertThatThrownBy(() -> validador.validar("tambem-nao")).isInstanceOf(TokenGoogleInvalidoException.class);

        assertThat(criado).isNotNull().isSameAs(ReflectionTestUtils.getField(validador, "verifier"));
    }
}
