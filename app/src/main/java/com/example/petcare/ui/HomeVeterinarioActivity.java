package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Veterinario;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;


public class HomeVeterinarioActivity extends AppCompatActivity {

    private BottomNavigationView bottomNav;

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

        setContentView(R.layout.activity_home_veterinario);

        bottomNav = findViewById(R.id.bottomNav);

        // botão voltar: vai ao Início e nunca sai da conta
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (bottomNav.getSelectedItemId() != R.id.navVetInicio) {
                    bottomNav.setSelectedItemId(R.id.navVetInicio);
                } else {
                    moveTaskToBack(true);
                }
            }
        });

        if (savedInstanceState == null) {
            abrirFragment(new VetInicioFragment());
            avisarSolicitacoesPendentes();
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.navVetInicio) {
                abrirFragment(new VetInicioFragment());
                return true;
            } else if (id == R.id.navVetChats) {
                abrirFragment(new ChatsFragment());
                return true;
            } else if (id == R.id.navVetMapa) {
                abrirFragment(new MapaFragment());
                return true;
            } else if (id == R.id.navVetConfig) {
                abrirFragment(new ConfiguracoesFragment());
                return true;
            } else if (id == R.id.navVetPerfil) {
                abrirFragment(new PerfilVeterinarioFragment());
                return true;
            }
            return false;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bottomNav == null) return; // tela encerrada no onCreate (sem sessão na memória)
        atualizarBadgePerfil();

        // confere pedidos de vínculo novos
        DataManager.getInstance().sincronizar(new DataManager.Resultado() {
            @Override
            public void ok() {
                if (!isFinishing() && !isDestroyed()) atualizarBadgePerfil();
            }

            @Override
            public void erro(String mensagem) {
            }
        });
    }

    private void abrirFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }


    public void atualizarBadgePerfil() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        int pendentes = vet == null ? 0
                : DataManager.getInstance().getSolicitacoesParaResponsavel(vet).size();

        if (pendentes > 0) {
            BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.navVetPerfil);
            badge.setVisible(true);
            badge.setNumber(pendentes);
        } else {
            bottomNav.removeBadge(R.id.navVetPerfil);
        }
    }

    private void avisarSolicitacoesPendentes() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) return;

        int pendentes = DataManager.getInstance().getSolicitacoesParaResponsavel(vet).size();
        if (pendentes > 0) {
            Toast.makeText(this,
                    "Você tem " + pendentes + " solicitação(ões) de vínculo para a sua clínica. Veja em Perfil.",
                    Toast.LENGTH_LONG).show();
        }
    }
}
