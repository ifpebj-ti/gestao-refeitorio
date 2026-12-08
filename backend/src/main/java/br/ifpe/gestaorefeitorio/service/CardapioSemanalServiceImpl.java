package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.CardapioSemanalDTO;
import br.ifpe.gestaorefeitorio.dto.CardapioSemanalMuralDTO;
import br.ifpe.gestaorefeitorio.model.CardapioSemanal;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.repository.CardapioSemanalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
@RequiredArgsConstructor
public class CardapioSemanalServiceImpl implements CardapioSemanalService {

    private final CardapioSemanalRepository cardapioSemanalRepository;
    private final JsonMapper jsonMapper;

    @Override
    @Transactional
    public CardapioSemanalDTO salvar(CardapioSemanalDTO grade, Usuario responsavel) {
        CardapioSemanal semana = cardapioSemanalRepository.findById(CardapioSemanal.ID_SEMANA_VIGENTE)
                .orElseGet(CardapioSemanal::new);
        // O que vai para o banco é o DTO já validado serializado de novo, e não o corpo recebido:
        // campos desconhecidos enviados pelo cliente não chegam a ser gravados.
        semana.setConteudo(jsonMapper.writeValueAsString(grade));
        semana.setAtualizadoEm(Instant.now());
        semana.setAtualizadoPor(responsavel);
        cardapioSemanalRepository.save(semana);

        log.info("Cardápio semanal salvo por {}", LogSeguro.email(responsavel.getEmail()));
        return grade;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CardapioSemanalDTO> buscar() {
        return cardapioSemanalRepository.findById(CardapioSemanal.ID_SEMANA_VIGENTE)
                .map(semana -> jsonMapper.readValue(semana.getConteudo(), CardapioSemanalDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CardapioSemanalMuralDTO> buscarMural() {
        return buscar().map(grade -> new CardapioSemanalMuralDTO(
                paraMural(grade.segunda()),
                paraMural(grade.terca()),
                paraMural(grade.quarta()),
                paraMural(grade.quinta()),
                paraMural(grade.sexta())));
    }

    private CardapioSemanalMuralDTO.Dia paraMural(CardapioSemanalDTO.Dia dia) {
        return new CardapioSemanalMuralDTO.Dia(paraMural(dia.cafe()), paraMural(dia.almoco()), paraMural(dia.jantar()));
    }

    private CardapioSemanalMuralDTO.Refeicao paraMural(CardapioSemanalDTO.Refeicao refeicao) {
        return new CardapioSemanalMuralDTO.Refeicao(
                refeicao.horario(),
                nomes(refeicao.itens()),
                nomes(refeicao.itensSalada()),
                refeicao.observacoes(),
                refeicao.pratoPrincipal(),
                refeicao.acompanhamentos(),
                refeicao.saladaSobremesa(),
                refeicao.bebida());
    }

    private List<CardapioSemanalMuralDTO.Item> nomes(List<CardapioSemanalDTO.Item> itens) {
        return itens == null ? null : itens.stream()
                .map(item -> new CardapioSemanalMuralDTO.Item(item.id(), item.nome()))
                .toList();
    }
}
