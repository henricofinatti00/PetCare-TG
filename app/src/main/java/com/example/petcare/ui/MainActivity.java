package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;

// boas-vindas; entra direto se já houver sessão
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        DataManager dm = DataManager.getInstance();
        if (dm.getTipoUsuarioLogado() != null) { // ainda logado na memória
            abrirInicio();
            return;
        }

        setContentView(R.layout.activity_main);

        final Button btnEntrar = findViewById(R.id.btnEntrar);
        final View btnCadastrar = findViewById(R.id.btnCadastrar);
        btnEntrar.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
        btnCadastrar.setOnClickListener(v -> startActivity(new Intent(this, CadastroEscolhaActivity.class)));

        if (dm.temSessaoSalva()) { // restaura o login salvo (botões bloqueados)
            final CharSequence textoOriginal = btnEntrar.getText();
            btnEntrar.setEnabled(false);
            btnCadastrar.setEnabled(false);
            btnEntrar.setText("Entrando...");
            dm.restaurarSessao(new DataManager.Resultado() {
                @Override
                public void ok() {
                    if (!isFinishing()) abrirInicio();
                }

                @Override
                public void erro(String mensagem) {
                    if (isFinishing()) return;
                    btnEntrar.setText(textoOriginal);
                    btnEntrar.setEnabled(true);
                    btnCadastrar.setEnabled(true);
                }
            });
        }
    }

    private void abrirInicio() {
        boolean tutor = DataManager.getInstance().getTipoUsuarioLogado() == DataManager.TipoUsuario.TUTOR;
        Intent home = new Intent(this, tutor ? TutorHomeActivity.class : HomeVeterinarioActivity.class);
        home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(home);
        finish();
    }
}
