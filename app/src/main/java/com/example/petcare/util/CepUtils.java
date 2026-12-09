package com.example.petcare.util;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// CEP: valida, formata e acha a posição no mapa
public class CepUtils {

    public static class Localizacao {
        public final double latitude;
        public final double longitude;
        // true = só achou a cidade
        public final boolean aproximada;

        Localizacao(double latitude, double longitude, boolean aproximada) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.aproximada = aproximada;
        }
    }

    private static final String USER_AGENT = "PetCare/1.0 (projeto academico TCC)";

    private CepUtils() {
    }

    // Texto

    // Só os dígitos: "12345-678" -> "12345678"
    public static String limpar(String cep) {
        return cep == null ? "" : cep.replaceAll("\\D", "");
    }

    public static boolean valido(String cep) {
        return limpar(cep).length() == 8;
    }

    // "12345678" -> "12345-678"
    public static String formatar(String cep) {
        String d = limpar(cep);
        return d.length() == 8 ? d.substring(0, 5) + "-" + d.substring(5) : (cep == null ? "" : cep);
    }

    // Localização

    // junta endereço e número (sem repetir)
    public static String enderecoComNumero(String endereco, String numero, boolean paraExibir) {
        String e = endereco == null ? "" : endereco.trim();
        String n = numero == null ? "" : numero.trim();
        if (n.isEmpty()) return e;
        if (java.util.regex.Pattern.compile("(?<![\\p{L}\\d])" + java.util.regex.Pattern.quote(n) + "(?![\\p{L}\\d])")
                .matcher(e).find()) {
            return e;
        }
        return paraExibir ? e + ", nº " + n : e + ", " + n;
    }

    public static Localizacao localizar(String cep, String endereco) throws Exception {
        return localizar(cep, endereco, "");
    }

    public static Localizacao localizar(String cep, String endereco, String numero) throws Exception {
        String d = limpar(cep);
        if (d.length() != 8) throw new Exception("CEP deve ter 8 dígitos");

        JSONObject via;
        try {
            via = buscarJson("https://viacep.com.br/ws/" + d + "/json/");
        } catch (IOException e) {
            throw new Exception("Sem conexão para validar o CEP. Verifique a internet e tente de novo.");
        }
        if (via == null || via.has("erro")) throw new Exception("CEP não encontrado");

        String logradouro = via.optString("logradouro", "").trim();
        String bairro = via.optString("bairro", "").trim();
        String cidade = via.optString("localidade", "").trim();
        String uf = via.optString("uf", "").trim();
        String cidadeUf = cidade + " - " + uf + ", Brasil";

        // Do mais preciso para o menos preciso
        List<String> tentativas = new ArrayList<>();
        String n = numero == null ? "" : numero.trim();
        if (endereco != null && !endereco.trim().isEmpty()) {
            tentativas.add(enderecoComNumero(endereco, n, false) + ", " + cidadeUf);
        }
        if (!logradouro.isEmpty()) {
            if (!n.isEmpty()) { // número primeiro; se não achar, só a rua
                tentativas.add(logradouro + ", " + n + ", " + (bairro.isEmpty() ? "" : bairro + ", ") + cidadeUf);
            }
            tentativas.add(logradouro + ", " + (bairro.isEmpty() ? "" : bairro + ", ") + cidadeUf);
        }

        try {
            boolean primeira = true;
            for (String q : tentativas) {
                if (!primeira) pausaNominatim();
                primeira = false;
                Localizacao loc = buscarNoMapa(q, false);
                if (loc != null) return loc;
            }

            // último recurso: centro da cidade
            if (!cidade.isEmpty()) {
                if (!tentativas.isEmpty()) pausaNominatim();
                Localizacao loc = buscarNoMapa(cidadeUf, true);
                if (loc != null) return loc;
            }
        } catch (IOException e) {
            throw new Exception("Sem conexão para localizar o endereço. Verifique a internet e tente de novo.");
        }

        throw new Exception("Não foi possível localizar esse endereço no mapa");
    }

    private static Localizacao buscarNoMapa(String consulta, boolean aproximada) throws Exception {
        String url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=br&q="
                + URLEncoder.encode(consulta, "UTF-8");

        String corpo = baixar(url);
        JSONArray lista = new JSONArray(corpo);
        if (lista.length() == 0) return null;

        JSONObject primeiro = lista.getJSONObject(0);
        double lat = Double.parseDouble(primeiro.getString("lat"));
        double lon = Double.parseDouble(primeiro.getString("lon"));
        return new Localizacao(lat, lon, aproximada);
    }

    // Nominatim: no máximo 1 consulta por segundo
    private static void pausaNominatim() {
        try {
            Thread.sleep(1100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static JSONObject buscarJson(String url) throws Exception {
        String corpo = baixar(url);
        return corpo.isEmpty() ? null : new JSONObject(corpo);
    }

    private static String baixar(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setRequestProperty("User-Agent", USER_AGENT);
        con.setRequestProperty("Accept", "application/json");
        con.setConnectTimeout(8000);
        con.setReadTimeout(15000);

        try {
            int codigo = con.getResponseCode();
            if (codigo == 400) throw new Exception("CEP inválido"); // ViaCEP: formato inválido
            if (codigo != 200) throw new IOException("HTTP " + codigo);

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(con.getInputStream(), "UTF-8"))) {
                String linha;
                while ((linha = br.readLine()) != null) sb.append(linha);
            }
            return sb.toString();
        } finally {
            con.disconnect();
        }
    }
}
