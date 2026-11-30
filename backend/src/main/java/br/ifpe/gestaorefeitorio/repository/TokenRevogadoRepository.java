package br.ifpe.gestaorefeitorio.repository;

import br.ifpe.gestaorefeitorio.model.TokenRevogado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface TokenRevogadoRepository extends JpaRepository<TokenRevogado, UUID> {

    // Token já expirado é recusado pela própria expiração; guardar o jti dele não serve mais para nada.
    @Modifying
    @Query("delete from TokenRevogado t where t.expiraEm < :agora")
    int apagarExpirados(@Param("agora") Instant agora);
}
