package com.example.petcare.ui;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.google.android.material.appbar.MaterialToolbar;


public class MapaActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mapa);

        MaterialToolbar toolbar = findViewById(R.id.toolbarMapa);
        toolbar.setNavigationOnClickListener(v -> finish());

        // só adiciona na primeira criação
        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainerMapa, new MapaFragment())
                    .commit();
        }
    }
}