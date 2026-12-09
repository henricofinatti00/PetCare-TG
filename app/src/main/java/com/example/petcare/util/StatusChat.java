package com.example.petcare.util;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

// status do atendimento e suas cores
public final class StatusChat {

    public static final String AGUARDANDO = "AGUARDANDO";
    public static final String EM_ANDAMENTO = "EM_ANDAMENTO";
    public static final String ENCERRADA = "ENCERRADA";

    // papel de quem escreveu para a clínica
    public static final String AUTOR = "AUTOR";
    // Papel do veterinário que atende a conversa
    public static final String ATENDENTE = "ATENDENTE";

    private enum Cor { VERDE, AMARELO, VERMELHO }

    private StatusChat() {
    }

    private static Cor cor(String status, String papel) {
        if (ENCERRADA.equals(status)) return Cor.VERDE;
        if (AGUARDANDO.equals(status) && AUTOR.equals(papel)) return Cor.VERMELHO;
        return Cor.AMARELO;
    }

    public static int fundo(String status, String papel) {
        switch (cor(status, papel)) {
            case VERDE:
                return Color.parseColor("#D7F0DC");
            case VERMELHO:
                return Color.parseColor("#FFD4D4");
            default:
                return Color.parseColor("#FFF3B8");
        }
    }

    public static int borda(String status, String papel) {
        switch (cor(status, papel)) {
            case VERDE:
                return Color.parseColor("#81C784");
            case VERMELHO:
                return Color.parseColor("#E57373");
            default:
                return Color.parseColor("#F2D66B");
        }
    }

    public static int texto(String status, String papel) {
        switch (cor(status, papel)) {
            case VERDE:
                return Color.parseColor("#1B5E20");
            case VERMELHO:
                return Color.parseColor("#B71C1C");
            default:
                return Color.parseColor("#7A5B00");
        }
    }

    public static String rotulo(String status, String papel) {
        if (ENCERRADA.equals(status)) return "Encerrada";
        if (AGUARDANDO.equals(status) && AUTOR.equals(papel)) return "Aguardando resposta";
        return "Em andamento";
    }

    // fundo arredondado na cor do status
    public static GradientDrawable forma(String status, String papel, float raioPx, int bordaPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fundo(status, papel));
        g.setCornerRadius(raioPx);
        if (bordaPx > 0) g.setStroke(bordaPx, borda(status, papel));
        return g;
    }
}
