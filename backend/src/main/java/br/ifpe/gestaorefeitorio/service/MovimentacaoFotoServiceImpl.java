package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.MovimentacaoFotoResponseDTO;
import br.ifpe.gestaorefeitorio.exception.ArquivoInvalidoException;
import br.ifpe.gestaorefeitorio.exception.MovimentacaoFotoNaoEncontradaException;
import br.ifpe.gestaorefeitorio.exception.MovimentacaoNaoEncontradaException;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.MovimentacaoFoto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoFotoRepository;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.UUID;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
@RequiredArgsConstructor
public class MovimentacaoFotoServiceImpl implements MovimentacaoFotoService {

    private static final Set<String> TIPOS_PERMITIDOS = Set.of("image/jpeg", "image/png");
    private static final long TAMANHO_MAXIMO_BYTES = 5L * 1024 * 1024; // 5MB

    private final MovimentacaoFotoRepository movimentacaoFotoRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    @Override
    public MovimentacaoFotoResponseDTO anexar(UUID movimentacaoId, MultipartFile arquivo, Usuario responsavel) {
        Movimentacao movimentacao = movimentacaoRepository.findById(movimentacaoId)
                .orElseThrow(() -> new MovimentacaoNaoEncontradaException(movimentacaoId));
        if (!podeAcessar(movimentacao, responsavel)) {
            log.info("Anexo de foto negado: movimentação {} de outro usuário, por {}",
                    movimentacaoId, LogSeguro.email(responsavel.getEmail()));
            throw new MovimentacaoNaoEncontradaException(movimentacaoId);
        }

        validar(arquivo);

        byte[] conteudo;
        try {
            conteudo = arquivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler o arquivo enviado", e);
        }
        // Grava o tipo detectado nos bytes, não o declarado, pra o GET da foto servir o tipo real.
        String contentTypeReal = AssinaturaImagem.detectarContentType(conteudo).orElseThrow(() -> {
            log.warn("Foto rejeitada por assinatura inválida: movimentação {}, content-type declarado {}, por {}",
                    movimentacaoId, arquivo.getContentType(), LogSeguro.email(responsavel.getEmail()));
            return new ArquivoInvalidoException("Conteúdo do arquivo não corresponde a uma imagem JPEG/PNG");
        });

        // Se já existir foto anexada, substitui (não é obrigatório nem impedido anexar de novo).
        MovimentacaoFoto foto = movimentacaoFotoRepository.findByMovimentacaoId(movimentacaoId)
                .orElseGet(MovimentacaoFoto::new);
        foto.setMovimentacao(movimentacao);
        foto.setContentType(contentTypeReal);
        foto.setTamanhoBytes(arquivo.getSize());
        foto.setConteudo(conteudo);
        foto = movimentacaoFotoRepository.save(foto);

        log.info("Foto anexada: movimentação {}, {} bytes, por {}",
                movimentacaoId, foto.getTamanhoBytes(), LogSeguro.email(responsavel.getEmail()));

        return new MovimentacaoFotoResponseDTO(
                movimentacaoId, foto.getContentType(), foto.getTamanhoBytes(), foto.getCriadoEm());
    }

    @Override
    public MovimentacaoFoto buscarPorMovimentacao(UUID movimentacaoId, Usuario usuario) {
        Movimentacao movimentacao = movimentacaoRepository.findById(movimentacaoId)
                .orElseThrow(() -> new MovimentacaoNaoEncontradaException(movimentacaoId));
        if (!podeAcessar(movimentacao, usuario)) {
            log.info("Acesso à foto negado: movimentação {} de outro usuário, por {}", movimentacaoId, LogSeguro.email(usuario.getEmail()));
            throw new MovimentacaoFotoNaoEncontradaException(movimentacaoId);
        }
        return movimentacaoFotoRepository.findByMovimentacaoId(movimentacaoId)
                .orElseThrow(() -> new MovimentacaoFotoNaoEncontradaException(movimentacaoId));
    }

    // A NUTRICIONISTA confere todo o estoque; a COZINHA só mexe nas evidências do que ela registrou (IDOR).
    // A resposta negada é 404, igual à de quem não tem foto, para não confirmar o que existe.
    private boolean podeAcessar(Movimentacao movimentacao, Usuario usuario) {
        if (usuario.getPerfil() == Perfil.NUTRICIONISTA) {
            return true;
        }
        Usuario dono = movimentacao.getResponsavel();
        return dono != null && dono.getId() != null && dono.getId().equals(usuario.getId());
    }

    private void validar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ArquivoInvalidoException("Arquivo é obrigatório");
        }
        if (!TIPOS_PERMITIDOS.contains(arquivo.getContentType())) {
            throw new ArquivoInvalidoException("Tipo de arquivo não permitido (aceito apenas JPEG/PNG)");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO_BYTES) {
            throw new ArquivoInvalidoException("Arquivo excede o tamanho máximo permitido (5MB)");
        }
    }
}
