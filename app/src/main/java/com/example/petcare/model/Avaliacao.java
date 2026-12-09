package com.example.petcare.model;

// avaliação com 6 categorias e comentário
public class Avaliacao {

    // chaves das categorias, na ordem da tela
    public static final String[] CHAVES = {
            "nota_atendimento", "nota_cuidado", "nota_qualidade",
            "nota_seguranca", "nota_precos", "nota_responsabilidade"
    };

    // Títulos do formulário de avaliação
    public static final String[] TITULOS = {
            "Atendimento", "Cuidado e bem-estar animal", "Qualidade do serviço",
            "Segurança e estrutura", "Transparência e custos", "Responsabilidade e confiança"
    };

    // Títulos da tela de resultados (mais curtos)
    public static final String[] TITULOS_RESUMO = {
            "Atendimento", "Cuidado e bem-estar", "Qualidade do serviço",
            "Segurança e estrutura", "Transparência e custos", "Responsabilidade e confiança"
    };

    public static final String[] DESCRICOES = {
            "Cordialidade, atenção e comunicação.",
            "Tratamento, conforto e manejo do animal.",
            "Qualidade percebida dos procedimentos.",
            "Higiene, organização e segurança.",
            "Clareza dos preços e cobranças.",
            "Postura profissional e comprometimento."
    };

    public static final int QTD_CATEGORIAS = CHAVES.length;

    private final Object autor;       // quem avaliou (tutor ou veterinário)
    private final String autorNome;
    private final int[] notas;        // uma nota por categoria
    private final String comentario;

    public Avaliacao(Object autor, String autorNome, int[] notas, String comentario) {
        this.autor = autor;
        this.autorNome = autorNome;
        this.notas = notas.clone();
        this.comentario = comentario == null ? "" : comentario;
    }

    public Object getAutor() { return autor; }
    public String getAutorNome() { return autorNome; }
    public String getComentario() { return comentario; }

    // nota da categoria (0 = sem nota)
    public int getNota(int categoria) { return notas[categoria]; }

    // média das categorias
    public double getMedia() {
        int soma = 0, n = 0;
        for (int v : notas) {
            if (v > 0) {
                soma += v;
                n++;
            }
        }
        return n == 0 ? 0 : (double) soma / n;
    }

    // Nota geral arredondada (1 a 5)
    public int getNota() {
        return (int) Math.round(getMedia());
    }
}
