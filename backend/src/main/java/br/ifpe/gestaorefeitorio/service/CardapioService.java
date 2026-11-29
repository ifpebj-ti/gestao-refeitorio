package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.CardapioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.CardapioResponseDTO;
import br.ifpe.gestaorefeitorio.dto.ProjecaoConsumoDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface CardapioService {
    /** Recusa (409) um segundo cardápio para a mesma data e refeição, e (400) produto repetido nos itens (#476). */
    CardapioResponseDTO cadastrar(CardapioRequestDTO request);

    /** Substitui refeição, data, pessoas estimadas e todos os itens, com as mesmas regras do cadastro (#476). */
    CardapioResponseDTO editar(UUID id, CardapioRequestDTO request);

    /** Remove o cardápio e os itens dele (#476). */
    void excluir(UUID id);

    List<CardapioResponseDTO> listarTodos();

    CardapioResponseDTO buscarPorId(UUID id);

    List<ProjecaoConsumoDTO> projetarConsumoPorPeriodo(LocalDate dataInicio, LocalDate dataFim);
}
