package br.ifpe.gestaorefeitorio.model.enums;

/** Por onde a conta entra (#464): cada conta tem um provedor só, para não existir acesso paralelo. */
public enum ProvedorAutenticacao {
    GOOGLE,
    LOCAL
}
