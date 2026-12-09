package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.util.CpfUtils;

public class CadastroTutorActivity extends AppCompatActivity {

    private EditText edtNome, edtCpf, edtEmail, edtSenha;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastro_tutor);

        edtNome = findViewById(R.id.edtNome);
        edtCpf = findViewById(R.id.edtCpf);
        edtEmail = findViewById(R.id.edtEmail);
        edtSenha = findViewById(R.id.edtSenha);

        findViewById(R.id.btnSalvarTutor).setOnClickListener(v -> salvarTutor());
    }

    private void salvarTutor() {
        String nome = edtNome.getText().toString().trim();
        String cpf = CpfUtils.somenteDigitos(edtCpf.getText().toString());
        String email = edtEmail.getText().toString().trim();
        String senha = edtSenha.getText().toString().trim();

        if (nome.isEmpty() || cpf.isEmpty() || email.isEmpty() || senha.isEmpty()) {
            Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show();
            return;
        }
        if (cpf.length() != 11) {
            Toast.makeText(this, "O CPF deve ter 11 dígitos", Toast.LENGTH_SHORT).show();
            return;
        }

        final View btn = findViewById(R.id.btnSalvarTutor);
        btn.setEnabled(false);

        DataManager.getInstance().cadastrarTutor(nome, cpf, email, senha, new DataManager.Resultado() {
            @Override
            public void ok() {
                Toast.makeText(CadastroTutorActivity.this, "Cadastro realizado com sucesso!",
                        Toast.LENGTH_SHORT).show();
                Intent home = new Intent(CadastroTutorActivity.this, TutorHomeActivity.class);
                home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(home);
                finish();
            }

            @Override
            public void erro(String mensagem) {
                btn.setEnabled(true);
                Toast.makeText(CadastroTutorActivity.this, mensagem, Toast.LENGTH_LONG).show();
            }
        });
    }
}
