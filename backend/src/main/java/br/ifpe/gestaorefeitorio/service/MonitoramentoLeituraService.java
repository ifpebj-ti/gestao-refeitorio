package br.ifpe.gestaorefeitorio.service;

public interface MonitoramentoLeituraService {
    void registrar(String identidade, String origem, String rota, String recurso, int status, String correlationId);
}
