package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;

public class CadastroEscolhaActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastro_escolha);

        findViewById(R.id.cardTutor).setOnClickListener(v ->
                startActivity(new Intent(this, CadastroTutorActivity.class)));

        findViewById(R.id.cardVeterinario).setOnClickListener(v ->
                startActivity(new Intent(this, CadastroVeterinarioActivity.class)));
    }
}
