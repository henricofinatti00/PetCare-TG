package com.example.petcare.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.net.Api;
import com.example.petcare.util.FotoUtils;

import org.json.JSONArray;
import org.json.JSONObject;

// resumo do perfil de quem está no chat
public class PerfilResumoActivity extends AppCompatActivity {

    public static final String EXTRA_TIPO = "tipo";   // "TUTOR" ou "VETERINARIO"
    public static final String EXTRA_ID = "id";
    public static final String EXTRA_NOME = "nome";

    private ImageView imgFoto;
    private TextView txtNome, txtLinha1, txtLinha2, txtLinha3, txtCarregando, txtTituloPets;
    private LinearLayout containerPets;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_perfil_resumo);

        String tipo = getIntent().getStringExtra(EXTRA_TIPO);
        long id = getIntent().getLongExtra(EXTRA_ID, 0);
        if (tipo == null || id <= 0) {
            finish();
            return;
        }

        findViewById(R.id.btnVoltarResumo).setOnClickListener(v -> finish());
        imgFoto = findViewById(R.id.imgFotoResumo);
        txtNome = findViewById(R.id.txtNomeResumo);
        txtLinha1 = findViewById(R.id.txtLinha1Resumo);
        txtLinha2 = findViewById(R.id.txtLinha2Resumo);
        txtLinha3 = findViewById(R.id.txtLinha3Resumo);
        txtCarregando = findViewById(R.id.txtCarregandoResumo);
        txtTituloPets = findViewById(R.id.txtTituloPetsResumo);
        containerPets = findViewById(R.id.containerPetsResumo);

        String nome = getIntent().getStringExtra(EXTRA_NOME);
        if (nome != null) txtNome.setText(nome);

        Api.get("/perfis/" + tipo.toLowerCase() + "/" + id, new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                if (isFinishing() || !(json instanceof JSONObject)) return;
                try {
                    mostrar((JSONObject) json);
                } catch (Exception e) {
                    txtCarregando.setText("Não foi possível mostrar este perfil.");
                }
            }

            @Override
            public void falha(int status, String mensagem) {
                if (isFinishing()) return;
                txtCarregando.setText(mensagem);
                Toast.makeText(PerfilResumoActivity.this, mensagem, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void mostrar(JSONObject p) throws Exception {
        txtCarregando.setVisibility(View.GONE);
        boolean tutor = "TUTOR".equals(p.optString("tipo"));

        String nome = p.optString("nome");
        txtNome.setText(tutor ? nome : "Dr(a). " + nome);
        FotoUtils.mostrar(imgFoto, p.isNull("foto_uri") ? null : p.optString("foto_uri"),
                R.drawable.ic_pessoa_placeholder);

        if (tutor) {
            linha(txtLinha1, "Tutor");
            String desde = p.optString("membro_desde", "");
            if (desde.length() >= 10) {
                linha(txtLinha2, "No PetCare desde " + desde.substring(8, 10) + "/" + desde.substring(5, 7)
                        + "/" + desde.substring(0, 4));
            }

            JSONArray animais = p.optJSONArray("animais");
            int n = animais == null ? 0 : animais.length();
            txtTituloPets.setVisibility(View.VISIBLE);
            txtTituloPets.setText(n == 0 ? "Pets" : "Pets (" + n + ")");
            if (n == 0) {
                TextView vazio = new TextView(this);
                vazio.setText("Este tutor ainda não cadastrou pets.");
                vazio.setTextColor(getResources().getColor(R.color.gray_text));
                vazio.setTextSize(14);
                vazio.setPadding(0, 12, 0, 0);
                containerPets.addView(vazio);
            }
            LayoutInflater inflater = LayoutInflater.from(this);
            for (int i = 0; i < n; i++) {
                containerPets.addView(cardDoPet(inflater, containerPets, animais.getJSONObject(i)));
            }
        } else {
            linha(txtLinha1, p.isNull("crmv") ? "" : "CRMV " + p.optString("crmv"));
            String esp = p.isNull("especialidade") ? "" : p.optString("especialidade");
            int idade = p.optInt("idade", 0);
            linha(txtLinha2, esp + (!esp.isEmpty() && idade > 0 ? " · " : "") + (idade > 0 ? idade + " anos" : ""));
            linha(txtLinha3, p.isNull("clinica") ? "" : "Clínica: " + p.optString("clinica"));
        }
    }

    // card do perfil de um animal
    public static View cardDoPet(LayoutInflater inflater, ViewGroup pai, JSONObject a) {
        View card = inflater.inflate(R.layout.item_pet_resumo, pai, false);
        FotoUtils.mostrar((ImageView) card.findViewById(R.id.imgFotoPetResumo),
                a.isNull("foto_uri") ? null : a.optString("foto_uri"), R.drawable.ic_pet_placeholder);
        ((TextView) card.findViewById(R.id.txtNomePetResumo)).setText(a.optString("nome"));

        String raca = a.isNull("raca") ? "" : a.optString("raca");
        ((TextView) card.findViewById(R.id.txtEspecieResumo))
                .setText(a.optString("especie") + (raca.isEmpty() ? "" : " · " + raca));
        ((TextView) card.findViewById(R.id.txtPorteResumo))
                .setText(a.optString("porte") + " · " + a.optInt("idade") + " ano(s)");

        String desc = a.isNull("descricao") ? "" : a.optString("descricao").trim();
        TextView txtDesc = card.findViewById(R.id.txtDescricaoResumo);
        if (!desc.isEmpty()) {
            txtDesc.setText(desc);
            txtDesc.setVisibility(View.VISIBLE);
        }
        return card;
    }

    private void linha(TextView tv, String texto) {
        if (texto == null || texto.isEmpty()) return;
        tv.setText(texto);
        tv.setVisibility(View.VISIBLE);
    }
}
