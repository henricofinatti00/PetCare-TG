package com.example.petcare.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.petcare.R;
import com.example.petcare.net.Api;
import com.example.petcare.util.FotoCache;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.example.petcare.util.StatusChat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// tela de conversa (tutor e veterinário)
public class ChatActivity extends AppCompatActivity {

    public static final String EXTRA_CAMINHO = "caminho";
    public static final String EXTRA_TITULO = "titulo";
    public static final String EXTRA_SUBTITULO = "subtitulo";
    // ids dos animais escolhidos (só no 1º envio)
    public static final String EXTRA_ANIMAIS = "animais";

    private static final long INTERVALO_MS = 4000;

    private String caminho;
    private final List<Mensagem> mensagens = new ArrayList<>();
    private MensagemAdapter adapter;
    private RecyclerView lista;
    private EditText edtMensagem;
    private View btnEnviar;
    private TextView txtVazio, txtSubtitulo, txtStatus, btnAcao, txtEncerrado;
    private View layoutEnvio;
    private ImageView imgAvatar;
    private TextView txtBanner;
    private long[] animaisParaEnviar;
    private String contraparteAtual = ""; // evita recarregar o avatar sem mudança
    private float dp;

    private String status = null;            // status: AGUARDANDO, EM_ANDAMENTO ou ENCERRADA
    private String papel = StatusChat.AUTOR; // AUTOR ou ATENDENTE
    private long conversaId = -1;

    private long ultimoId = 0;
    private boolean buscando = false;
    private boolean enviando = false;
    private boolean primeiraBusca = true;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable atualizador = new Runnable() {
        @Override
        public void run() {
            buscarNovas();
            handler.postDelayed(this, INTERVALO_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        caminho = getIntent().getStringExtra(EXTRA_CAMINHO);
        if (caminho == null) {
            finish();
            return;
        }

        ((TextView) findViewById(R.id.txtTituloChat)).setText(getIntent().getStringExtra(EXTRA_TITULO));
        dp = getResources().getDisplayMetrics().density;
        txtSubtitulo = findViewById(R.id.txtSubtituloChat);
        mostrarSubtitulo(getIntent().getStringExtra(EXTRA_SUBTITULO));
        txtStatus = findViewById(R.id.txtStatusChat);
        btnAcao = findViewById(R.id.btnAcaoChat);
        layoutEnvio = findViewById(R.id.layoutEnvio);
        txtEncerrado = findViewById(R.id.txtChatEncerrado);
        btnAcao.setOnClickListener(v -> acaoDoStatus());
        imgAvatar = findViewById(R.id.imgAvatarChat);
        animaisParaEnviar = getIntent().getLongArrayExtra(EXTRA_ANIMAIS);
        txtBanner = findViewById(R.id.txtBannerAnimais);
        txtBanner.setOnClickListener(v -> abrirDetalhesDosAnimais());
        findViewById(R.id.btnVoltarChat).setOnClickListener(v -> finish());

        txtVazio = findViewById(R.id.txtChatVazio);
        edtMensagem = findViewById(R.id.edtMensagem);
        btnEnviar = findViewById(R.id.btnEnviarMensagem);

        lista = findViewById(R.id.recyclerMensagens);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        lista.setLayoutManager(lm);
        adapter = new MensagemAdapter();
        lista.setAdapter(adapter);

        btnEnviar.setOnClickListener(v -> enviar());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (caminho != null) handler.post(atualizador);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(atualizador);
    }

    // servidor

    private void buscarNovas() {
        if (buscando) return;
        buscando = true;
        Api.get(caminho + "?apos=" + ultimoId, new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                buscando = false;
                if (isFinishing()) return;
                try {
                    atualizarCabecalho((JSONObject) json);
                    JSONArray arr = ((JSONObject) json).getJSONArray("mensagens");
                    int inicio = mensagens.size();
                    for (int i = 0; i < arr.length(); i++) adicionar(arr.getJSONObject(i));
                    mostrarNovas(inicio);
                } catch (Exception e) {
                    // resposta inesperada: tenta no próximo ciclo
                }
                primeiraBusca = false;
                atualizarVazio();
            }

            @Override
            public void falha(int status, String mensagem) {
                buscando = false;
                if (isFinishing()) return;
                // erro de regra: avisa e volta
                if (primeiraBusca && (status == 403 || status == 404 || status == 422)) {
                    Toast.makeText(ChatActivity.this, mensagem, Toast.LENGTH_LONG).show();
                    finish();
                }
            }
        });
    }

    private void enviar() {
        if (enviando) return;
        String texto = edtMensagem.getText().toString().trim();
        if (texto.isEmpty()) return;

        JSONObject corpo = new JSONObject();
        try {
            corpo.put("texto", texto);
            // atendimento novo leva os animais
            if (status == null && animaisParaEnviar != null && animaisParaEnviar.length > 0) {
                JSONArray ids = new JSONArray();
                for (long id : animaisParaEnviar) ids.put(id);
                corpo.put("animais", ids);
            }
        } catch (JSONException e) {
            return;
        }

        enviando = true;
        btnEnviar.setEnabled(false);
        Api.post(caminho, corpo, new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                enviando = false;
                btnEnviar.setEnabled(true);
                if (isFinishing()) return;
                try {
                    atualizarCabecalho((JSONObject) json); // a resposta traz o status do atendimento
                    int inicio = mensagens.size();
                    adicionar((JSONObject) json);
                    mostrarNovas(inicio);
                } catch (Exception e) {
                    // a mensagem foi salva; a próxima busca mostra
                }
                edtMensagem.setText("");
                atualizarVazio();
            }

            @Override
            public void falha(int status, String mensagem) {
                enviando = false;
                btnEnviar.setEnabled(true);
                if (!isFinishing()) {
                    Toast.makeText(ChatActivity.this, mensagem, Toast.LENGTH_LONG).show();
                }
            }
        });
    }



    // status do atendimento

    private void mostrarSubtitulo(String texto) {
        if (texto == null || texto.isEmpty()) return;
        txtSubtitulo.setText(texto);
        txtSubtitulo.setVisibility(View.VISIBLE);
    }

    // lê status, papel e atendente
    private void atualizarCabecalho(JSONObject o) {
        if (o.has("papel") && !o.isNull("papel")) papel = o.optString("papel", papel);
        if (o.has("conversa_id") && !o.isNull("conversa_id")) conversaId = o.optLong("conversa_id", conversaId);
        if (o.has("status")) status = o.isNull("status") ? null : o.optString("status");
        if (o.has("animais")) atualizarBanner(o.optJSONArray("animais"));
        if (o.has("contraparte")) definirContraparte(o.isNull("contraparte") ? null : o.optJSONObject("contraparte"));
        if (o.has("atendente_nome") && !o.isNull("atendente_nome") && StatusChat.AUTOR.equals(papel)) {
            mostrarSubtitulo("Atendente: " + o.optString("atendente_nome"));
        }
        aplicarStatus();
    }

    // foto de quem está do outro lado; toque abre o perfil
    private void definirContraparte(JSONObject cp) {
        if (cp == null) {
            imgAvatar.setVisibility(View.GONE);
            contraparteAtual = "";
            return;
        }
        final String tipo = cp.optString("tipo", "");
        final long id = cp.optLong("id", 0);
        final String nome = cp.optString("nome", "");
        String hash = cp.isNull("foto_hash") ? "" : cp.optString("foto_hash", "");

        imgAvatar.setVisibility(View.VISIBLE);
        String chave = tipo + ":" + id + ":" + hash;
        if (!chave.equals(contraparteAtual)) {
            contraparteAtual = chave;
            FotoCache.carregar(tipo, id, hash, imgAvatar, R.drawable.ic_pessoa_placeholder);
        }
        imgAvatar.setOnClickListener(v -> {
            Intent i = new Intent(this, PerfilResumoActivity.class);
            i.putExtra(PerfilResumoActivity.EXTRA_TIPO, tipo);
            i.putExtra(PerfilResumoActivity.EXTRA_ID, id);
            i.putExtra(PerfilResumoActivity.EXTRA_NOME, nome);
            startActivity(i);
        });
    }

    // aviso dos animais para o veterinário
    private void atualizarBanner(JSONArray animais) {
        if (animais == null || animais.length() == 0 || !StatusChat.ATENDENTE.equals(papel)) {
            txtBanner.setVisibility(View.GONE);
            return;
        }
        String texto = animais.length() == 1
                ? "Animal: " + animais.optJSONObject(0).optString("nome") + " - Detalhes"
                : "Lista de Animais - Detalhes";
        SpannableString s = new SpannableString(texto);
        int ini = texto.lastIndexOf("Detalhes");
        s.setSpan(new StyleSpan(Typeface.BOLD), ini, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new UnderlineSpan(), ini, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(0xFF1565C0), ini, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        txtBanner.setText(s);
        txtBanner.setVisibility(View.VISIBLE);
    }

    // popup com o perfil dos animais
    private void abrirDetalhesDosAnimais() {
        if (conversaId < 0) return;
        Api.get("/conversas/" + conversaId + "/animais", new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                if (isFinishing() || !(json instanceof JSONArray)) return;
                JSONArray lista = (JSONArray) json;
                if (lista.length() == 0) return;

                BottomSheetDialog dialogo = new BottomSheetDialog(ChatActivity.this);
                View v = LayoutInflater.from(ChatActivity.this).inflate(R.layout.sheet_animais_chat, null);
                ((TextView) v.findViewById(R.id.txtTituloSheetAnimais)).setText(lista.length() == 1
                        ? "Animal: " + lista.optJSONObject(0).optString("nome") : "Lista de Animais");
                LinearLayout container = v.findViewById(R.id.containerSheetAnimais);
                LayoutInflater inflater = LayoutInflater.from(ChatActivity.this);
                for (int i = 0; i < lista.length(); i++) {
                    JSONObject a = lista.optJSONObject(i);
                    if (a != null) container.addView(PerfilResumoActivity.cardDoPet(inflater, container, a));
                }
                dialogo.setContentView(v);
                dialogo.show();
            }

            @Override
            public void falha(int status, String mensagem) {
                if (!isFinishing()) Toast.makeText(ChatActivity.this, mensagem, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void aplicarStatus() {
        boolean encerrada = StatusChat.ENCERRADA.equals(status);
        boolean atendente = StatusChat.ATENDENTE.equals(papel);

        if (status == null) { // ainda não há atendimento: só aparece o campo para escrever
            txtStatus.setVisibility(View.GONE);
            btnAcao.setVisibility(View.GONE);
            txtEncerrado.setVisibility(View.GONE);
            layoutEnvio.setVisibility(View.VISIBLE);
            return;
        }

        txtStatus.setText(StatusChat.rotulo(status, papel));
        txtStatus.setTextColor(StatusChat.texto(status, papel));
        txtStatus.setBackground(StatusChat.forma(status, papel, 12 * dp, 0));
        txtStatus.setVisibility(View.VISIBLE);

        btnAcao.setVisibility(atendente ? View.VISIBLE : View.GONE);
        btnAcao.setText(encerrada ? "Reabrir" : "Encerrar");

        layoutEnvio.setVisibility(encerrada ? View.GONE : View.VISIBLE);
        txtEncerrado.setVisibility(encerrada ? View.VISIBLE : View.GONE);
        txtEncerrado.setText(atendente
                ? "Atendimento encerrado. Toque em Reabrir para continuar a conversa."
                : "Atendimento encerrado. Para uma nova conversa, toque em Contatar na página da clínica.");
    }

    // encerra ou reabre o atendimento
    private void acaoDoStatus() {
        if (StatusChat.ENCERRADA.equals(status)) {
            alterarStatus("reabrir");
            return;
        }
        new AlertDialog.Builder(this, R.style.DialogoPetCare)
                .setTitle("Encerrar atendimento?")
                .setMessage("O tutor não poderá enviar novas mensagens neste atendimento. "
                        + "Você pode reabri-lo depois, se o tutor ainda não tiver aberto outro.")
                .setPositiveButton("Encerrar", (d, w) -> alterarStatus("encerrar"))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void alterarStatus(final String acao) {
        if (conversaId < 0) return;
        btnAcao.setEnabled(false);
        Api.post("/conversas/" + conversaId + "/" + acao, new JSONObject(), new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                btnAcao.setEnabled(true);
                if (isFinishing()) return;
                if (json instanceof JSONObject) status = ((JSONObject) json).optString("status", status);
                aplicarStatus();
                Toast.makeText(ChatActivity.this,
                        "encerrar".equals(acao) ? "Atendimento encerrado" : "Atendimento reaberto",
                        Toast.LENGTH_SHORT).show();
            }

            @Override
            public void falha(int statusHttp, String mensagem) {
                btnAcao.setEnabled(true);
                if (!isFinishing()) Toast.makeText(ChatActivity.this, mensagem, Toast.LENGTH_LONG).show();
            }
        });
    }

    // lista


    private void adicionar(JSONObject j) throws JSONException {
        long id = j.getLong("id");
        if (id <= ultimoId) return;
        String nome = j.isNull("remetente_nome") ? "" : j.optString("remetente_nome", "");
        mensagens.add(new Mensagem(j.getString("texto"), j.optString("criada_em", ""),
                j.optBoolean("minha", false), nome));
        ultimoId = id;
    }

    private void mostrarNovas(int inicio) {
        int qtd = mensagens.size() - inicio;
        if (qtd <= 0) return;
        adapter.notifyItemRangeInserted(inicio, qtd);
        lista.scrollToPosition(mensagens.size() - 1);
    }

    private void atualizarVazio() {
        txtVazio.setVisibility(mensagens.isEmpty() && !primeiraBusca ? View.VISIBLE : View.GONE);
    }

    public static String formatarHora(String dataHora) {
        if (dataHora == null || dataHora.length() < 16) return "";
        String hoje = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        String hm = dataHora.substring(11, 16);
        if (dataHora.startsWith(hoje)) return hm;
        return dataHora.substring(8, 10) + "/" + dataHora.substring(5, 7) + " " + hm;
    }

    // modelo e adapter

    private static class Mensagem {
        final String texto, criadaEm, remetente;
        final boolean minha;

        Mensagem(String texto, String criadaEm, boolean minha, String remetente) {
            this.texto = texto;
            this.criadaEm = criadaEm;
            this.minha = minha;
            this.remetente = remetente;
        }
    }

    private class MensagemAdapter extends RecyclerView.Adapter<MensagemAdapter.VH> {

        class VH extends RecyclerView.ViewHolder {
            final LinearLayout caixa;
            final TextView nome, texto, hora;

            VH(View v) {
                super(v);
                caixa = v.findViewById(R.id.caixaMensagem);
                nome = v.findViewById(R.id.txtNomeMensagem);
                texto = v.findViewById(R.id.txtTextoMensagem);
                hora = v.findViewById(R.id.txtHoraMensagem);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_mensagem, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Mensagem m = mensagens.get(position);
            h.texto.setText(m.texto);
            h.hora.setText(formatarHora(m.criadaEm));

            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) h.caixa.getLayoutParams();
            lp.gravity = m.minha ? Gravity.END : Gravity.START;
            h.caixa.setLayoutParams(lp);

            h.texto.setBackgroundResource(m.minha ? R.drawable.bg_balao_minha : R.drawable.bg_balao_outro);
            h.texto.setTextColor(ContextCompat.getColor(h.itemView.getContext(),
                    m.minha ? R.color.white : R.color.black));

            if (!m.minha && !m.remetente.isEmpty()) {
                h.nome.setText(m.remetente);
                h.nome.setVisibility(View.VISIBLE);
            } else {
                h.nome.setVisibility(View.GONE);
            }
        }

        @Override
        public int getItemCount() {
            return mensagens.size();
        }
    }
}
