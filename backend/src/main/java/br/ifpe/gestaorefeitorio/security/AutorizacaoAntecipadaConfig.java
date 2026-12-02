package br.ifpe.gestaorefeitorio.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class AutorizacaoAntecipadaConfig implements WebMvcConfigurer {

    private final AutorizacaoAntecipadaInterceptor autorizacaoAntecipadaInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(autorizacaoAntecipadaInterceptor);
    }
}
