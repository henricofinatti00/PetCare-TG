package com.example.petcare.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// foto de perfil: reduz e vira texto base64
public final class FotoUtils {

    private static final int LADO_MAX = 512;
    private static final int QUALIDADE_JPEG = 80;
    private static final String PREFIXO = "data:image/jpeg;base64,";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Resultado {
        void pronto(String fotoBase64);

        void erro(String mensagem);
    }

    private FotoUtils() {
    }

    // converte em segundo plano
    public static void converter(Context contexto, final Uri uri, final Resultado r) {
        final Context ctx = contexto.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                String foto = null;
                String erro = null;
                try {
                    foto = paraBase64(ctx, uri);
                } catch (Exception | OutOfMemoryError e) {
                    erro = "Não foi possível ler essa imagem";
                }
                final String f = foto;
                final String msg = erro;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (f != null) r.pronto(f);
                        else r.erro(msg != null ? msg : "Não foi possível ler essa imagem");
                    }
                });
            }
        });
    }

    private static String paraBase64(Context ctx, Uri uri) throws Exception {
        // 1) lê só o tamanho
        BitmapFactory.Options opcoes = new BitmapFactory.Options();
        opcoes.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, opcoes);
        }
        if (opcoes.outWidth <= 0 || opcoes.outHeight <= 0) throw new Exception("imagem inválida");

        // 2) decodifica já reduzida
        int amostra = 1;
        while ((opcoes.outWidth / (amostra * 2)) >= LADO_MAX && (opcoes.outHeight / (amostra * 2)) >= LADO_MAX) {
            amostra *= 2;
        }
        opcoes = new BitmapFactory.Options();
        opcoes.inSampleSize = amostra;
        Bitmap bmp;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opcoes);
        }
        if (bmp == null) throw new Exception("imagem inválida");

        // 3) ajusta tamanho e rotação
        float escala = Math.min(1f, (float) LADO_MAX / Math.max(bmp.getWidth(), bmp.getHeight()));
        Matrix m = new Matrix();
        m.postScale(escala, escala);
        int graus = rotacaoExif(ctx, uri);
        if (graus != 0) m.postRotate(graus);
        Bitmap final_ = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);

        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        final_.compress(Bitmap.CompressFormat.JPEG, QUALIDADE_JPEG, saida);
        return PREFIXO + Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP);
    }

    private static int rotacaoExif(Context ctx, Uri uri) {
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) return 0;
            int o = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) return 90;
            if (o == ExifInterface.ORIENTATION_ROTATE_180) return 180;
            if (o == ExifInterface.ORIENTATION_ROTATE_270) return 270;
        } catch (Exception ignorado) {
        }
        return 0;
    }

    // decodifica a foto (null se inválida)
    public static Bitmap decodificar(String foto) {
        if (foto == null || !foto.startsWith("data:image")) return null;
        try {
            byte[] bytes = Base64.decode(foto.substring(foto.indexOf(',') + 1), Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    // mostra a foto ou a imagem genérica
    public static void mostrar(ImageView img, String foto, int imagemGenerica) {
        img.setImageResource(imagemGenerica);
        mostrar(img, foto);
    }

    // mostra a foto salva
    public static void mostrar(ImageView img, String foto) {
        if (foto == null || foto.isEmpty()) return;
        try {
            if (foto.startsWith("data:image")) {
                String b64 = foto.substring(foto.indexOf(',') + 1);
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) img.setImageBitmap(bmp);
            }
        } catch (Exception ignorado) {
        }
    }
}
