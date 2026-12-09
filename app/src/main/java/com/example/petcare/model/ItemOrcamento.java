package com.example.petcare.model;

// um serviço com preço da clínica
public class ItemOrcamento {

    public enum Categoria {
        CONSULTA("Consulta e atendimento emergencial"),
        EXAMES("Exames laboratoriais e de imagem"),
        MEDICAMENTOS("Medicamentos e materiais"),
        CIRURGIA("Cirurgia, anestesia e internação"),
        ADICIONAIS("Serviços adicionais");

        private final String rotulo;

        Categoria(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }

        @Override
        public String toString() {
            return rotulo; // usado pelo Spinner
        }
    }

    private final Categoria categoria;
    private final String descricao;
    private final double valor;
    private final String justificativa;

    public ItemOrcamento(Categoria categoria, String descricao, double valor, String justificativa) {
        this.categoria = categoria;
        this.descricao = descricao;
        this.valor = valor;
        this.justificativa = justificativa == null ? "" : justificativa;
    }

    public Categoria getCategoria() { return categoria; }
    public String getDescricao() { return descricao; }
    public double getValor() { return valor; }
    public String getJustificativa() { return justificativa; }
}
