package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.petcare.R;
import com.example.petcare.net.Api;
import com.example.petcare.util.FotoCache;
import com.example.petcare.util.StatusChat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

// aba Chats: lista as conversas
public class ChatsFragment extends Fragment {

    private static final long INTERVALO_MS = 8000;

    private final List<Conversa> conversas = new ArrayList<>();
    private ConversaAdapter adapter;
    private TextView txtSemChats;
    private boolean carregou = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable atualizador = new Runnable() {
        @Override
        public void run() {
            carregar();
            handler.postDelayed(this, INTERVALO_MS);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_chats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        txtSemChats = view.findViewById(R.id.txtSemChats);
        RecyclerView recycler = view.findViewById(R.id.recyclerConversas);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ConversaAdapter();
        recycler.setAdapter(adapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.post(atualizador);
    }

    @Override
    public void onPause() {
        super.onPause();
        handler.removeCallbacks(atualizador);
    }

    private void carregar() {
        Api.get("/conversas", new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                if (!isAdded() || !(json instanceof JSONArray)) return;
                JSONArray arr = (JSONArray) json;
                List<Conversa> novas = new ArrayList<>();
                try {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject j = arr.getJSONObject(i);
                        JSONObject cp = j.isNull("contraparte") ? null : j.optJSONObject("contraparte");
                        Conversa nova = new Conversa(j.getString("titulo"), j.optString("subtitulo", ""),
                                j.getString("caminho"), j.optString("ultima_em", ""),
                                j.isNull("ultima_mensagem") ? "" : j.optString("ultima_mensagem", ""),
                                j.optString("status", StatusChat.EM_ANDAMENTO), j.optString("papel", StatusChat.AUTOR));
                        if (cp != null) { // quem está do outro lado (para mostrar a foto)
                            nova.cpTipo = cp.optString("tipo", "");
                            nova.cpId = cp.optLong("id", 0);
                            nova.cpHash = cp.isNull("foto_hash") ? "" : cp.optString("foto_hash", "");
                        }
                        novas.add(nova);
                    }
                } catch (Exception e) {
                    return;
                }
                conversas.clear();
                conversas.addAll(novas);
                carregou = true;
                adapter.notifyDataSetChanged();
                txtSemChats.setVisibility(conversas.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void falha(int status, String mensagem) {
                // sem conexão: mantém o que já está na tela
            }
        });
    }

    private static class Conversa {
        final String titulo, subtitulo, caminho, ultimaEm, previa, status, papel;
        String cpTipo = "", cpHash = ""; // tipo e hash da foto de quem está do outro lado
        long cpId = 0;

        Conversa(String titulo, String subtitulo, String caminho, String ultimaEm, String previa,
                 String status, String papel) {
            this.status = status;
            this.papel = papel;
            this.titulo = titulo;
            this.subtitulo = subtitulo;
            this.caminho = caminho;
            this.ultimaEm = ultimaEm;
            this.previa = previa;
        }
    }

    private class ConversaAdapter extends RecyclerView.Adapter<ConversaAdapter.VH> {

        class VH extends RecyclerView.ViewHolder {
            final ImageView avatar;
            final TextView titulo, hora, subtitulo, previa, statusConversa;

            VH(View v) {
                super(v);
                avatar = v.findViewById(R.id.imgAvatarConversa);
                titulo = v.findViewById(R.id.txtTituloConversa);
                hora = v.findViewById(R.id.txtHoraConversa);
                subtitulo = v.findViewById(R.id.txtSubtituloConversa);
                previa = v.findViewById(R.id.txtPreviaConversa);
                statusConversa = v.findViewById(R.id.txtStatusConversa);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_conversa, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final Conversa c = conversas.get(position);
            h.titulo.setText(c.titulo);
            if (c.cpTipo.isEmpty()) {
                h.avatar.setTag(null);
                h.avatar.setImageResource(R.drawable.ic_pessoa_placeholder); // sem atendente ainda: imagem genérica
            } else {
                FotoCache.carregar(c.cpTipo, c.cpId, c.cpHash, h.avatar, R.drawable.ic_pessoa_placeholder);
            }
            h.hora.setText(ChatActivity.formatarHora(c.ultimaEm));
            h.previa.setText(c.previa);
            h.subtitulo.setText(c.subtitulo);
            h.subtitulo.setVisibility(c.subtitulo.isEmpty() ? View.GONE : View.VISIBLE);

            // cor do card conforme o status
            float dp = getResources().getDisplayMetrics().density;
            h.itemView.setBackground(StatusChat.forma(c.status, c.papel, 16 * dp, Math.max(1, (int) dp)));
            h.statusConversa.setText(StatusChat.rotulo(c.status, c.papel));
            h.statusConversa.setTextColor(StatusChat.texto(c.status, c.papel));
            h.itemView.setOnClickListener(v -> {
                Intent i = new Intent(requireContext(), ChatActivity.class);
                i.putExtra(ChatActivity.EXTRA_CAMINHO, c.caminho);
                i.putExtra(ChatActivity.EXTRA_TITULO, c.titulo);
                i.putExtra(ChatActivity.EXTRA_SUBTITULO, c.subtitulo);
                startActivity(i);
            });
        }

        @Override
        public int getItemCount() {
            return conversas.size();
        }
    }
}
