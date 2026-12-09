package com.example.petcare.net;

import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.example.petcare.PetCareApp;

import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


public class Api {


    public static final String BASE_URL = "http://10.56.58.81/petcare-api";

    public interface Callback {
        // json = JSONObject, JSONArray ou null
        void sucesso(Object json);

        void falha(int status, String mensagem);
    }

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile String token;

    private Api() {
    }

    public static void setToken(String novo) {
        token = novo;
    }

    public static String getToken() {
        return token;
    }

    public static void get(String caminho, Callback cb) {
        requisicao("GET", caminho, null, cb);
    }

    public static void post(String caminho, JSONObject corpo, Callback cb) {
        requisicao("POST", caminho, corpo, cb);
    }

    public static void put(String caminho, JSONObject corpo, Callback cb) {
        requisicao("PUT", caminho, corpo, cb);
    }

    public static void delete(String caminho, Callback cb) {
        requisicao("DELETE", caminho, null, cb);
    }

    // mostra um aviso curto na tela
    public static void avisar(final String mensagem) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (PetCareApp.get() != null) {
                    Toast.makeText(PetCareApp.get(), mensagem, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    public static void requisicao(final String metodo, final String caminho, final JSONObject corpo,
                                  final Callback cb) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                int status = 0;
                Object json = null;
                String erro = null;
                HttpURLConnection con = null;
                try {
                    con = (HttpURLConnection) new URL(BASE_URL + caminho).openConnection();
                    con.setRequestMethod(metodo);
                    con.setConnectTimeout(8000);
                    con.setReadTimeout(20000);
                    con.setRequestProperty("Accept", "application/json");
                    if (token != null) {
                        con.setRequestProperty("Authorization", "Bearer " + token);
                    }
                    if (corpo != null) {
                        byte[] dados = corpo.toString().getBytes(StandardCharsets.UTF_8);
                        con.setDoOutput(true);
                        con.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                        OutputStream os = con.getOutputStream();
                        os.write(dados);
                        os.close();
                    }

                    status = con.getResponseCode();
                    InputStream is = status >= 400 ? con.getErrorStream() : con.getInputStream();
                    String texto = is == null ? "" : ler(is).trim();
                    if (!texto.isEmpty()) {
                        json = new JSONTokener(texto).nextValue();
                    }
                    if (status >= 400) {
                        erro = (json instanceof JSONObject && ((JSONObject) json).has("erro"))
                                ? ((JSONObject) json).getString("erro")
                                : "Erro " + status + " no servidor";
                    }
                } catch (IOException e) {
                    status = 0;
                    erro = "Sem conexão com o servidor. Confira se o Apache e o MySQL estão ligados e o endereço da API.";
                } catch (Exception e) {
                    status = status == 0 ? -1 : status;
                    erro = "Resposta inválida do servidor";
                } finally {
                    if (con != null) con.disconnect();
                }

                final int st = status;
                final Object resp = json;
                final String msg = erro;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (cb == null) return;
                        if (msg == null) {
                            cb.sucesso(resp);
                        } else {
                            cb.falha(st, msg);
                        }
                    }
                });
            }
        });
    }

    private static String ler(InputStream is) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) != -1) out.write(buf, 0, n);
        is.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
