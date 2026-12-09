package com.example.petcare.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.petcare.R;
import com.example.petcare.adapter.AnimalAdapter;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Animal;
import com.example.petcare.model.Tutor;
import com.example.petcare.util.FotoUtils;
import com.google.android.material.imageview.ShapeableImageView;

import java.util.List;

public class PerfilFragment extends Fragment {

    private ShapeableImageView imgFoto;
    private TextView txtNome, txtSemPets;
    private RecyclerView recyclerPets;

    private final ActivityResultLauncher<String> seletorImagem =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                final Tutor tutor = DataManager.getInstance().getTutorLogado();
                if (tutor == null) return;
                FotoUtils.converter(requireContext(), uri, new FotoUtils.Resultado() {
                    @Override
                    public void pronto(String foto) {
                        tutor.setFotoUri(foto);
                        if (isAdded()) FotoUtils.mostrar(imgFoto, foto);
                        DataManager.getInstance().salvarFoto(foto); // grava no banco
                    }

                    @Override
                    public void erro(String mensagem) {
                        if (isAdded()) Toast.makeText(requireContext(), mensagem, Toast.LENGTH_SHORT).show();
                    }
                });
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_perfil, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        imgFoto = view.findViewById(R.id.imgFotoPerfil);
        txtNome = view.findViewById(R.id.txtNomeTutor);
        txtSemPets = view.findViewById(R.id.txtSemPets);
        recyclerPets = view.findViewById(R.id.recyclerPets);
        recyclerPets.setLayoutManager(new LinearLayoutManager(requireContext()));

        imgFoto.setOnClickListener(v -> seletorImagem.launch("image/*"));

        view.findViewById(R.id.btnNovoPet).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CadastroAnimalActivity.class)));
    }

    @Override
    public void onResume() {
        super.onResume();
        carregarPerfil();
    }

    private void carregarPerfil() {
        Tutor tutor = DataManager.getInstance().getTutorLogado();
        if (tutor == null) {
            Toast.makeText(requireContext(), "Nenhum tutor logado", Toast.LENGTH_SHORT).show();
            return;
        }

        txtNome.setText(tutor.getNome());

        FotoUtils.mostrar(imgFoto, tutor.getFotoUri());

        List<Animal> pets = DataManager.getInstance().getAnimaisDoTutor(tutor);
        txtSemPets.setVisibility(pets.isEmpty() ? View.VISIBLE : View.GONE);
        recyclerPets.setVisibility(pets.isEmpty() ? View.GONE : View.VISIBLE);

        AnimalAdapter adapter = new AnimalAdapter(pets, new AnimalAdapter.OnPetAcaoListener() {
            @Override
            public void onEditar(int posicao) {
                Intent intent = new Intent(requireContext(), CadastroAnimalActivity.class);
                intent.putExtra(CadastroAnimalActivity.EXTRA_POSICAO, posicao);
                startActivity(intent);
            }

            @Override
            public void onExcluir(int posicao) {
                confirmarExclusao(pets.get(posicao));
            }
        });
        recyclerPets.setAdapter(adapter);
    }

    private void confirmarExclusao(Animal pet) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Excluir pet")
                .setMessage("Tem certeza que deseja excluir " + pet.getNome()
                        + "? Essa ação não pode ser desfeita.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", (dialog, which) -> {
                    DataManager.getInstance().removerAnimal(pet);
                    Toast.makeText(requireContext(), pet.getNome() + " foi excluído",
                            Toast.LENGTH_SHORT).show();
                    carregarPerfil();
                })
                .show();
    }
}
