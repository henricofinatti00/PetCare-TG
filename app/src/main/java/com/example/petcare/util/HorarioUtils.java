package com.example.petcare.util;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// horário de funcionamento das clínicas
public class HorarioUtils {

    private static final TimeZone BRASILIA = TimeZone.getTimeZone("America/Sao_Paulo");

    private static final String DIA =
            "(?:(?:seg|ter|qua|qui|sex|sab|dom)[a-z]*|mo|tu|we|th|fr|sa|su)";
    private static final Pattern P_DIA =
            Pattern.compile("\\b(" + DIA + ")\\b(?:\\s*-\\s*\\b(" + DIA + ")\\b)?");
    private static final Pattern P_HORA = Pattern.compile(
            "(\\d{1,2})(?:[:h](\\d{2})?)?\\s*-\\s*(\\d{1,2})(?:[:h](\\d{2})?)?");

    // nomes curtos dos dias (0 = segunda)
    public static final String[] NOMES_DIAS = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};

    private HorarioUtils() {
    }

    // Montagem (campos -> texto)

    // resume os dias marcados
    public static String descreverDias(boolean[] dias) {
        if (dias == null || dias.length != 7) return "";

        int marcados = 0;
        for (boolean d : dias) if (d) marcados++;
        if (marcados == 0) return "";
        if (marcados == 7) return "Todos os dias";

        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < 7) {
            if (!dias[i]) {
                i++;
                continue;
            }
            int j = i;
            while (j + 1 < 7 && dias[j + 1]) j++;

            if (j - i + 1 >= 3) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(NOMES_DIAS[i]).append('-').append(NOMES_DIAS[j]);
            } else {
                for (int k = i; k <= j; k++) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(NOMES_DIAS[k]);
                }
            }
            i = j + 1;
        }
        return sb.toString();
    }

    // monta o texto que o analisar() entende
    public static String montar(boolean aberto24h, String abertura, String fechamento, boolean[] dias) {
        String diasTxt = descreverDias(dias);
        if (diasTxt.isEmpty()) return "";

        // "24 horas" também faz o painel da clínica mostrar o selo "24h"
        if (aberto24h) return diasTxt + " 24 horas";

        if (abertura == null || abertura.isEmpty()
                || fechamento == null || fechamento.isEmpty()) return "";

        return diasTxt + " " + abertura + "-" + fechamento;
    }

    public static String montar(String abertura, String fechamento, boolean[] dias) {
        return montar(false, abertura, fechamento, dias);
    }

    // Tradução (OSM -> português)

    public static String traduzir(String osm) {
        if (osm == null || osm.trim().isEmpty()) return "";

        String s = osm.trim();
        if (s.equals("24/7")) return "Aberto 24 horas, todos os dias";

        s = s.replaceAll("\\bMo\\b", "Seg")
                .replaceAll("\\bTu\\b", "Ter")
                .replaceAll("\\bWe\\b", "Qua")
                .replaceAll("\\bTh\\b", "Qui")
                .replaceAll("\\bFr\\b", "Sex")
                .replaceAll("\\bSa\\b", "Sáb")
                .replaceAll("\\bSu\\b", "Dom")
                .replaceAll("\\bPH\\b", "feriados")
                .replaceAll("\\boff\\b", "fechado");

        // Cada regra em uma linha
        return s.replaceAll("\\s*;\\s*", "\n");
    }

    // Aberto / fechado

    // Horário semanal já interpretado
    public static class Agenda {
        // dias: 0 = segunda ... 6 = domingo (minutos desde 00:00)
        private final List<List<int[]>> dias;

        private Agenda(List<List<int[]>> dias) {
            this.dias = dias;
        }

        // resumo de hoje: abre e fecha
        public String resumoDeHoje() {
            Calendar agora = Calendar.getInstance(BRASILIA);
            int hoje = (agora.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            List<int[]> faixas = dias.get(hoje);

            if (faixas.isEmpty()) return "Hoje: fechado";

            StringBuilder sb = new StringBuilder("Hoje: ");
            for (int i = 0; i < faixas.size(); i++) {
                int[] f = faixas.get(i);
                if (f[0] == 0 && f[1] == 1440) {
                    sb.append("aberto 24 horas");
                } else {
                    if (i > 0) sb.append("; ");
                    sb.append("abre às ").append(formatarMinutos(f[0]))
                            .append(" e fecha às ").append(formatarMinutos(f[1]));
                }
            }
            return sb.toString();
        }

        private static String formatarMinutos(int minutos) {
            return String.format(Locale.US, "%02d:%02d", (minutos / 60) % 24, minutos % 60);
        }

        // Está aberto agora, no horário de Brasília?
        public boolean estaAberto() {
            return estaAberto(Calendar.getInstance(BRASILIA));
        }

        public boolean estaAberto(Calendar agora) {
            int hoje = (agora.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Calendar: domingo = 1
            int ontem = (hoje + 6) % 7;
            int minutos = agora.get(Calendar.HOUR_OF_DAY) * 60 + agora.get(Calendar.MINUTE);

            for (int[] f : dias.get(hoje)) {
                if (f[0] <= f[1]) {
                    if (minutos >= f[0] && minutos < f[1]) return true;
                } else if (minutos >= f[0]) {
                    return true; // vira a noite (ex: 22:00-02:00): parte de hoje
                }
            }
            for (int[] f : dias.get(ontem)) {
                if (f[0] > f[1] && minutos < f[1]) return true; // parte que sobrou de ontem
            }
            return false;
        }
    }

    // interpreta o texto (null se não entender)
    public static Agenda analisar(String texto) {
        if (texto == null || texto.trim().isEmpty()) return null;

        String s = normalizar(texto);

        List<List<int[]>> dias = new ArrayList<>();
        for (int i = 0; i < 7; i++) dias.add(new ArrayList<int[]>());

        boolean algumaRegra = false;

        for (String regra : s.split("[;\\n]")) {
            String r = regra.trim();
            if (r.isEmpty()) continue;
            if (r.contains("feriado") || r.matches(".*\\bph\\b.*")) continue; // ignora feriados

            boolean fechado = r.matches(".*\\b(?:off|fechado|fechada|folga)\\b.*");
            r = r.replaceAll("\\b(?:off|fechado|fechada|folga)\\b", " ");

            // Faixas de horário (08:00-18:00, 8h-18h, 8h30-12h...)
            List<int[]> faixas = new ArrayList<>();
            Matcher mh = P_HORA.matcher(r);
            StringBuffer semHoras = new StringBuffer();
            while (mh.find()) {
                int h1 = Integer.parseInt(mh.group(1));
                int m1 = mh.group(2) == null ? 0 : Integer.parseInt(mh.group(2));
                int h2 = Integer.parseInt(mh.group(3));
                int m2 = mh.group(4) == null ? 0 : Integer.parseInt(mh.group(4));
                if (h1 > 24 || h2 > 24 || m1 > 59 || m2 > 59) return null;
                faixas.add(new int[]{h1 * 60 + m1, h2 * 60 + m2});
                mh.appendReplacement(semHoras, " ");
            }
            mh.appendTail(semHoras);
            r = semHoras.toString();

            // 24 horas
            boolean h24 = r.matches(".*(?:24/7|24 ?horas?|24 ?h).*");
            r = r.replaceAll("24/7|24 ?horas?|24 ?h", " ");
            if (h24 && faixas.isEmpty()) faixas.add(new int[]{0, 1440});

            // Palavras que não mudam o sentido
            r = r.replaceAll("\\b(?:todos|os|dias|diariamente|todo|dia|aberto|das|de|do|e|horas|hora)\\b", " ");

            // Dias da semana (seg-sex, sab, mo-fr...)
            boolean[] marcados = new boolean[7];
            boolean achouDia = false;
            Matcher md = P_DIA.matcher(r);
            StringBuffer sobra = new StringBuffer();
            while (md.find()) {
                int a = indiceDia(md.group(1));
                int b = md.group(2) == null ? a : indiceDia(md.group(2));
                achouDia = true;
                int i = a;
                while (true) {
                    marcados[i] = true;
                    if (i == b) break;
                    i = (i + 1) % 7;
                }
                md.appendReplacement(sobra, " ");
            }
            md.appendTail(sobra);

            // sobrou algo desconhecido: não adivinha
            if (sobra.toString().matches(".*[a-z0-9].*")) return null;

            if (!fechado && faixas.isEmpty()) {
                if (achouDia) return null; // tem dia mas não tem horário
                continue;
            }

            if (!achouDia) Arrays.fill(marcados, true); // sem dia = todos os dias

            for (int i = 0; i < 7; i++) {
                if (marcados[i]) {
                    dias.set(i, fechado ? new ArrayList<int[]>() : new ArrayList<>(faixas));
                }
            }
            algumaRegra = true;
        }

        return algumaRegra ? new Agenda(dias) : null;
    }

    private static String normalizar(String texto) {
        String s = Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");                 // tira acentos
        s = s.replaceAll("[\u2013\u2014]", "-");            // travessões
        s = s.replaceAll("-?\\s*feiras?\\b", "");           // "segunda-feira" -> "segunda"
        s = s.replaceAll("\\b(?:as|ate)\\b", "-");          // "8h às 18h"
        s = s.replaceAll("\\s+a\\s+", "-");                 // "seg a sex"
        return s;
    }

    private static int indiceDia(String t) {
        if (t.startsWith("seg") || t.equals("mo")) return 0;
        if (t.startsWith("ter") || t.equals("tu")) return 1;
        if (t.startsWith("qua") || t.equals("we")) return 2;
        if (t.startsWith("qui") || t.equals("th")) return 3;
        if (t.startsWith("sex") || t.equals("fr")) return 4;
        if (t.startsWith("sab") || t.equals("sa")) return 5;
        return 6; // dom / su
    }
}
