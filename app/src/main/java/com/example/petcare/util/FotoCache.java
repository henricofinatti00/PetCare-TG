package com.example.petcare.util;

import android.graphics.Bitmap;
import android.widget.ImageView;

import com.example.petcare.net.Api;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// avatares do chat com cache em memória
public final class FotoCache {

    private static final class Entrada {
        final String hash;
        final Bitmap bitmap;

        Entrada(String hash, Bitmap bitmap) {
            this.hash = hash;
            this.bitmap = bitmap;
        }
    }

    private static final Map<String, Entrada> CACHE = new HashMap<>();
    private static final Set<String> BUSCANDO = new HashSet<>();

    private FotoCache() {
    }

    public static void carregar(String tipo, long id, String hash, final ImageView alvo, int generica) {
        final String chave = tipo.toUpperCase() + ":" + id;
        alvo.setTag(chave);

        if (hash == null || hash.isEmpty()) { // sem foto
            CACHE.remove(chave);
            alvo.setImageResource(generica);
            return;
        }

        Entrada e = CACHE.get(chave);
        if (e != null && e.hash.equals(hash)) {
            alvo.setImageBitmap(e.bitmap);
            return;
        }

        alvo.setImageResource(generica);
        if (!BUSCANDO.add(chave)) return; // já buscando essa pessoa

        final String hashFinal = hash;
        Api.get("/perfis/" + tipo.toLowerCase() + "/" + id + "/foto", new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                BUSCANDO.remove(chave);
                try {
                    JSONObject o = (JSONObject) json;
                    Bitmap bmp = o.isNull("foto_uri") ? null : FotoUtils.decodificar(o.getString("foto_uri"));
                    if (bmp == null) return;
                    CACHE.put(chave, new Entrada(hashFinal, bmp));
                    if (chave.equals(alvo.getTag())) alvo.setImageBitmap(bmp);
                } catch (Exception ignorado) {
                }
            }

            @Override
            public void falha(int status, String mensagem) {
                BUSCANDO.remove(chave);
            }
        });
    }

    // Esquece tudo (ao sair da conta)
    public static void limpar() {
        CACHE.clear();
        BUSCANDO.clear();
    }
}
