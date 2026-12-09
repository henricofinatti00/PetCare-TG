package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.util.CpfUtils;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;


public class LoginActivity extends AppCompatActivity {

    private TextInputLayout layoutCpf, layoutSenha;
    private TextInputEditText edtCpf, edtSenha;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        layoutCpf = findViewById(R.id.layoutCpfLogin);
        layoutSenha = findViewById(R.id.layoutSenhaLogin);
        edtCpf = findViewById(R.id.edtCpfLogin);
        edtSenha = findViewById(R.id.edtSenhaLogin);


        edtSenha.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                fazerLogin();
                return true;
            }
            return false;
        });

        findViewById(R.id.btnEntrarConfirmar).setOnClickListener(v -> fazerLogin());
        findViewById(R.id.txtIrCadastro).setOnClickListener(v ->
                startActivity(new Intent(this, CadastroEscolhaActivity.class)));
    }

    private void fazerLogin() {
        layoutCpf.setError(null);
        layoutSenha.setError(null);

        String cpfDigitado = edtCpf.getText() == null ? "" : edtCpf.getText().toString();
        String senha = edtSenha.getText() == null ? "" : edtSenha.getText().toString();
        String cpf = CpfUtils.somenteDigitos(cpfDigitado);

        boolean valido = true;

        if (cpf.isEmpty()) {
            layoutCpf.setError("Informe o CPF");
            valido = false;
        } else if (!CpfUtils.isValido(cpf)) {
            layoutCpf.setError("CPF inválido");
            valido = false;
        }

        if (senha.isEmpty()) {
            layoutSenha.setError("Informe a senha");
            valido = false;
        }

        if (!valido) return;

        final View btnEntrar = findViewById(R.id.btnEntrarConfirmar);
        btnEntrar.setEnabled(false);

        // confere CPF e senha no servidor
        DataManager.getInstance().login(cpf, senha, new DataManager.Resultado() {
            @Override
            public void ok() {
                boolean tutor = DataManager.getInstance().getTipoUsuarioLogado()
                        == DataManager.TipoUsuario.TUTOR;
                Intent home = new Intent(LoginActivity.this,
                        tutor ? TutorHomeActivity.class : HomeVeterinarioActivity.class);
                // tela inicial vira a base: voltar não retorna ao login
                home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(home);
                finish();
            }

            @Override
            public void erro(String mensagem) {
                btnEntrar.setEnabled(true);
                if (mensagem.startsWith("Senha")) {
                    layoutSenha.setError(mensagem);
                } else {
                    Snackbar.make(findViewById(android.R.id.content), mensagem,
                            Snackbar.LENGTH_LONG).show();
                }
            }
        });
    }
}
