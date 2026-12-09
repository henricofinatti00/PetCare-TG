package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;

// tela principal do tutor (barra de baixo)
public class TutorHomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // sem usuário na memória: restaura a sessão
        if (DataManager.getInstance().getTipoUsuarioLogado() == null) {
            Intent i = new Intent(this, MainActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
            return;
        }

        setContentView(R.layout.activity_tutor_home);

        final BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        // botão voltar: vai ao Perfil e nunca sai da conta
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (bottomNav.getSelectedItemId() != R.id.navPerfil) {
                    bottomNav.setSelectedItemId(R.id.navPerfil);
                } else {
                    moveTaskToBack(true);
                }
            }
        });

        if (savedInstanceState == null) {
            abrirFragment(new PerfilFragment());
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.navPerfil) {
                abrirFragment(new PerfilFragment());
                return true;
            } else if (id == R.id.navChats) {
                abrirFragment(new ChatsFragment());
                return true;
            } else if (id == R.id.navMapa) {
                abrirFragment(new MapaFragment());
                return true;
            } else if (id == R.id.navConfiguracoes) {
                abrirFragment(new ConfiguracoesFragment());
                return true;
            }
            return false;
        });
    }

    private void abrirFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }
}
