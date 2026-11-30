package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.CardapioSemanalDTO;
import br.ifpe.gestaorefeitorio.dto.CardapioSemanalMuralDTO;
import br.ifpe.gestaorefeitorio.model.Usuario;

import java.util.Optional;

public interface CardapioSemanalService {

    /** Substitui a grade da semana vigente (#508). */
    CardapioSemanalDTO salvar(CardapioSemanalDTO grade, Usuario responsavel);

    /** Grade completa, com quantidades e insumos; vazio enquanto ninguém salvou. */
    Optional<CardapioSemanalDTO> buscar();

    /** Só o que pode aparecer nas TVs, sem login: sem quantidades, pessoas estimadas, insumos nem texto livre. */
    Optional<CardapioSemanalMuralDTO> buscarMural();
}
