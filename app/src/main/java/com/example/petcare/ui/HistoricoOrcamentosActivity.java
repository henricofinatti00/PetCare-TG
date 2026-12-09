package com.example.petcare.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Clinica;
import com.example.petcare.model.ItemOrcamento;
import com.example.petcare.model.ItemOrcamento.Categoria;
import com.example.petcare.model.Veterinario;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

// tela Preços e Orçamentos
public class HistoricoOrcamentosActivity extends AppCompatActivity {

    public static final String EXTRA_CHAVE = "extra_chave";
    public static final String EXTRA_NOME = "extra_nome";

    private static final Locale PT_BR = new Locale("pt", "BR");

    private String chave;
    private LinearLayout container;
    private float dp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historico_orcamentos);

        chave = getIntent().getStringExtra(EXTRA_CHAVE);
        if (chave == null) {
            finish();
            return;
        }

        dp = getResources().getDisplayMetrics().density;
        container = findViewById(R.id.containerHistorico);
        ((TextView) findViewById(R.id.txtClinicaHistorico)).setText(getIntent().getStringExtra(EXTRA_NOME));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (container != null) montar(); // atualiza ao voltar da edição dos preços
    }

    private void montar() {
        container.removeAllViews();

        Clinica clinica = DataManager.getInstance().getClinicaPorChave(chave);
        if (clinica == null) { // clínica do mapa: sem preços
            container.addView(texto("Esta clínica ainda não usa o PetCare e não cadastrou preços.",
                    14, R.color.gray_text, false, 20));
            return;
        }
        container.addView(cardPrecosClinica(clinica));
    }

    // preços da clínica por categoria
    private View cardPrecosClinica(Clinica clinica) {
        LinearLayout card = novoCard();
        card.addView(texto("Preços da clínica", 16, R.color.blue_primary_dark, true, 0));
        card.addView(texto("Informados pela própria clínica", 13, R.color.gray_text, false, 2));

        List<ItemOrcamento> precos = clinica.getPrecos();
        if (precos.isEmpty()) {
            card.addView(texto("A clínica ainda não cadastrou sua tabela de preços.",
                    14, R.color.gray_text, false, 10));
        } else {
            for (Categoria cat : Categoria.values()) {
                boolean titulo = false;
                for (ItemOrcamento p : precos) {
                    if (p.getCategoria() != cat) continue;
                    if (!titulo) {
                        card.addView(texto(cat.getRotulo(), 14, R.color.black, true, 12));
                        titulo = true;
                    }
                    card.addView(linhaValor("• " + p.getDescricao(), p.getValor(), 3));
                }
            }
        }

        // responsável edita direto daqui
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet != null && clinica.getResponsavel() == vet) {
            TextView editar = texto("Editar preços e orçamentos", 14, R.color.blue_primary, true, 14);
            editar.setOnClickListener(v -> {
                Intent i = new Intent(this, CadastroClinicaActivity.class);
                i.putExtra(CadastroClinicaActivity.EXTRA_CLINICA_CHAVE, chave);
                i.putExtra(CadastroClinicaActivity.EXTRA_ABRIR_PRECOS, true);
                startActivity(i);
            });
            card.addView(editar);
        }
        return card;
    }

    // Auxiliares

    private LinearLayout novoCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_white);
        int p = (int) (16 * dp);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (14 * dp);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView texto(String t, int sp, int corRes, boolean negrito, int margemTopoDp) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(sp);
        tv.setTextColor(ContextCompat.getColor(this, corRes));
        if (negrito) tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (margemTopoDp * dp);
        tv.setLayoutParams(lp);
        return tv;
    }

    // linha: descrição e valor
    private View linhaValor(String rotulo, double valor, int margemTopoDp) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (margemTopoDp * dp);
        linha.setLayoutParams(lp);

        TextView esq = new TextView(this);
        esq.setText(rotulo);
        esq.setTextSize(14);
        esq.setTextColor(ContextCompat.getColor(this, R.color.gray_text));
        esq.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView dir = new TextView(this);
        dir.setText(NumberFormat.getCurrencyInstance(PT_BR).format(valor));
        dir.setTextSize(14);
        dir.setTextColor(ContextCompat.getColor(this, R.color.gray_text));

        linha.addView(esq);
        linha.addView(dir);
        return linha;
    }
}
