package com.example.petcare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Veterinario;

// aba "Início" do veterinário
public class VetInicioFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_vet_inicio, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        TextView txtNome = view.findViewById(R.id.txtNomeVetHome);
        TextView txtCrmv = view.findViewById(R.id.txtCrmvHome);

        if (vet != null) {
            txtNome.setText("Dr(a). " + vet.getNome());
            txtCrmv.setText("CRMV: " + vet.getCrmv());
        }

        view.findViewById(R.id.cardCadastrarClinica).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CadastroClinicaActivity.class)));

        view.findViewById(R.id.cardMinhasClinicas).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ListaClinicasActivity.class)));
    }
}
