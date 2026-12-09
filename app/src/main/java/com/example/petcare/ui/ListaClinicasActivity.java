package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Clinica;
import com.example.petcare.model.Veterinario;
import com.example.petcare.util.CepUtils;
import com.example.petcare.util.HorarioUtils;

import java.util.List;

// Minhas Clínicas: cards com editar e excluir
public class ListaClinicasActivity extends AppCompatActivity {

    private LinearLayout containerClinicas;
    private TextView txtSemClinicas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lista_clinicas);

        containerClinicas = findViewById(R.id.containerMinhasClinicas);
        txtSemClinicas = findViewById(R.id.txtSemClinicas);

        findViewById(R.id.btnNovaClinica).setOnClickListener(v ->
                startActivity(new Intent(this, CadastroClinicaActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        carregarClinicas(); // atualiza depois de cadastrar/editar
    }

    private void carregarClinicas() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) {
            finish(); // só veterinário logado tem clínicas
            return;
        }

        // só as clínicas em que ele é responsável
        List<Clinica> minhas = DataManager.getInstance().getClinicasDoVeterinario(vet);

        containerClinicas.removeAllViews();
        txtSemClinicas.setVisibility(minhas.isEmpty() ? View.VISIBLE : View.GONE);

        for (Clinica clinica : minhas) {
            View card = LayoutInflater.from(this)
                    .inflate(R.layout.item_clinica_card, containerClinicas, false);

            ((TextView) card.findViewById(R.id.txtNomeClinicaCard)).setText(clinica.getNome());

            String cep = clinica.getCep();
            ((TextView) card.findViewById(R.id.txtEnderecoClinicaCard)).setText(
                    cep.isEmpty() ? clinica.getEnderecoCompleto()
                            : clinica.getEnderecoCompleto() + "\nCEP " + CepUtils.formatar(cep));

            String telefone = clinica.getTelefone();
            ((TextView) card.findViewById(R.id.txtTelefoneClinicaCard)).setText(
                    telefone == null || telefone.trim().isEmpty() ? "Telefone não informado" : telefone);

            ((TextView) card.findViewById(R.id.txtHorarioClinicaCard)).setText(textoHorario(clinica));

            card.findViewById(R.id.btnEditarClinica).setOnClickListener(v -> {
                Intent intent = new Intent(this, CadastroClinicaActivity.class);
                intent.putExtra(CadastroClinicaActivity.EXTRA_CLINICA_CHAVE, clinica.getChave());
                startActivity(intent);
            });

            card.findViewById(R.id.btnExcluirClinica).setOnClickListener(v ->
                    confirmarExclusao(clinica));

            containerClinicas.addView(card);
        }
    }

    // texto do horário da clínica
    private String textoHorario(Clinica clinica) {
        String dias = HorarioUtils.descreverDias(clinica.getDiasAbertos());
        if (!dias.isEmpty()) {
            if (clinica.isAberto24h()) {
                return dias + " · Aberto 24 horas";
            }
            if (!clinica.getHoraAbertura().isEmpty() && !clinica.getHoraFechamento().isEmpty()) {
                return dias + " · " + clinica.getHoraAbertura() + " às " + clinica.getHoraFechamento();
            }
        }
        String texto = clinica.getHorarioFuncionamento();
        return texto.isEmpty() ? "Horário não informado" : texto;
    }

    private void confirmarExclusao(Clinica clinica) {
        new AlertDialog.Builder(this)
                .setTitle("Excluir clínica")
                .setMessage("Tem certeza que deseja excluir " + clinica.getNome()
                        + "? Os vínculos de veterinários com ela também serão desfeitos. "
                        + "Essa ação não pode ser desfeita.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", (dialog, which) -> {
                    DataManager.getInstance().removerClinica(clinica);
                    Toast.makeText(this, clinica.getNome() + " foi excluída",
                            Toast.LENGTH_SHORT).show();
                    carregarClinicas();
                })
                .show();
    }
}
