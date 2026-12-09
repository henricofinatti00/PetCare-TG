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

public class CadastroVeterinarioActivity extends AppCompatActivity {

    private EditText edtNome, edtCpf, edtCrmv, edtEmail, edtSenha;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastro_veterinario);

        edtNome = findViewById(R.id.edtNomeVet);
        edtCpf = findViewById(R.id.edtCpfVet);
        edtCrmv = findViewById(R.id.edtCrmv);
        edtEmail = findViewById(R.id.edtEmailProfissional);
        edtSenha = findViewById(R.id.edtSenhaVet);

        findViewById(R.id.btnSalvarVet).setOnClickListener(v -> salvarVeterinario());
    }

    private void salvarVeterinario() {
        String nome = edtNome.getText().toString().trim();
        String cpf = CpfUtils.somenteDigitos(edtCpf.getText().toString());
        String crmv = edtCrmv.getText().toString().trim();
        String email = edtEmail.getText().toString().trim();
        String senha = edtSenha.getText().toString().trim();

        if (nome.isEmpty() || cpf.isEmpty() || crmv.isEmpty() || email.isEmpty() || senha.isEmpty()) {
            Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show();
            return;
        }
        if (cpf.length() != 11) {
            Toast.makeText(this, "O CPF deve ter 11 dígitos", Toast.LENGTH_SHORT).show();
            return;
        }

        final View btn = findViewById(R.id.btnSalvarVet);
        btn.setEnabled(false);

        DataManager.getInstance().cadastrarVeterinario(nome, cpf, crmv, email, senha,
                new DataManager.Resultado() {
                    @Override
                    public void ok() {
                        Toast.makeText(CadastroVeterinarioActivity.this, "Cadastro realizado com sucesso!",
                                Toast.LENGTH_SHORT).show();
                        Intent home = new Intent(CadastroVeterinarioActivity.this, HomeVeterinarioActivity.class);
                        home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(home);
                        finish();
                    }

                    @Override
                    public void erro(String mensagem) {
                        btn.setEnabled(true);
                        Toast.makeText(CadastroVeterinarioActivity.this, mensagem,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }
}
