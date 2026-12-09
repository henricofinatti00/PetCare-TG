package com.example.petcare.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Animal;
import com.example.petcare.model.Tutor;
import com.example.petcare.util.FotoUtils;

import java.util.List;

public class CadastroAnimalActivity extends AppCompatActivity {

    public static final String EXTRA_POSICAO = "extra_posicao";

    private static final String[] ESPECIES = {"Cachorro", "Gato", "Pássaro", "Coelho", "Outro"};
    private static final String[] PORTES = {"Pequeno", "Médio", "Grande"};

    private EditText edtNome, edtRaca, edtIdade, edtDescricao;
    private Spinner spinnerEspecie, spinnerPorte;
    private TextView txtTitulo, btnRemoverFoto;
    private ImageView imgFotoPet;
    private String fotoPet = null; // foto escolhida (null = sem foto)

    private final ActivityResultLauncher<String> seletorImagem =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                FotoUtils.converter(this, uri, new FotoUtils.Resultado() {
                    @Override
                    public void pronto(String foto) {
                        fotoPet = foto;
                        mostrarFoto();
                    }

                    @Override
                    public void erro(String mensagem) {
                        Toast.makeText(CadastroAnimalActivity.this, mensagem, Toast.LENGTH_SHORT).show();
                    }
                });
            });

    private int posicaoEdicao = -1; // 1 = cadastro novo; >=0 = edição
    private List<Animal> petsDoTutor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastro_animal);

        txtTitulo = findViewById(R.id.txtTituloCadastroPet);
        imgFotoPet = findViewById(R.id.imgFotoPet);
        btnRemoverFoto = findViewById(R.id.btnRemoverFotoPet);
        findViewById(R.id.btnEscolherFotoPet).setOnClickListener(v -> seletorImagem.launch("image/*"));
        imgFotoPet.setOnClickListener(v -> seletorImagem.launch("image/*"));
        btnRemoverFoto.setOnClickListener(v -> {
            fotoPet = null;
            mostrarFoto();
        });
        edtNome = findViewById(R.id.edtNomePet);
        edtRaca = findViewById(R.id.edtRacaPet);
        edtIdade = findViewById(R.id.edtIdadePet);
        edtDescricao = findViewById(R.id.edtDescricaoPet);
        spinnerEspecie = findViewById(R.id.spinnerEspecie);
        spinnerPorte = findViewById(R.id.spinnerPortePet);

        spinnerEspecie.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, ESPECIES));
        spinnerPorte.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, PORTES));

        Tutor tutorLogado = DataManager.getInstance().getTutorLogado();
        petsDoTutor = DataManager.getInstance().getAnimaisDoTutor(tutorLogado);

        posicaoEdicao = getIntent().getIntExtra(EXTRA_POSICAO, -1);
        if (posicaoEdicao >= 0 && posicaoEdicao < petsDoTutor.size()) {
            preencherParaEdicao(petsDoTutor.get(posicaoEdicao));
        }

        findViewById(R.id.btnSalvarPet).setOnClickListener(v -> salvarPet());
    }

    private void preencherParaEdicao(Animal animal) {
        txtTitulo.setText("Editar Pet");
        edtNome.setText(animal.getNome());
        edtRaca.setText(animal.getRaca());
        edtIdade.setText(String.valueOf(animal.getIdade()));
        edtDescricao.setText(animal.getDescricao());
        fotoPet = animal.getFotoUri();
        mostrarFoto();

        int indexEspecie = indexOf(ESPECIES, animal.getEspecie());
        spinnerEspecie.setSelection(indexEspecie >= 0 ? indexEspecie : 0);

        int indexPorte = indexOf(PORTES, animal.getPorte());
        spinnerPorte.setSelection(indexPorte >= 0 ? indexPorte : 0);
    }

    private void mostrarFoto() {
        FotoUtils.mostrar(imgFotoPet, fotoPet, R.drawable.ic_pet_placeholder);
        btnRemoverFoto.setVisibility(fotoPet == null || fotoPet.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private int indexOf(String[] array, String valor) {
        for (int i = 0; i < array.length; i++) {
            if (array[i].equalsIgnoreCase(valor)) {
                return i;
            }
        }
        return -1;
    }

    private void salvarPet() {
        String nome = edtNome.getText().toString().trim();
        String raca = edtRaca.getText().toString().trim();
        String idadeStr = edtIdade.getText().toString().trim();
        String descricao = edtDescricao.getText().toString().trim();
        String especie = (String) spinnerEspecie.getSelectedItem();
        String porte = (String) spinnerPorte.getSelectedItem();

        if (nome.isEmpty() || raca.isEmpty() || idadeStr.isEmpty()) {
            Toast.makeText(this, "Preencha nome, raça e idade", Toast.LENGTH_SHORT).show();
            return;
        }

        int idade = Integer.parseInt(idadeStr);
        Tutor tutorLogado = DataManager.getInstance().getTutorLogado();

        if (posicaoEdicao >= 0 && posicaoEdicao < petsDoTutor.size()) {
            // Edita os pets xd
            Animal animal = petsDoTutor.get(posicaoEdicao);
            animal.setNome(nome);
            animal.setEspecie(especie);
            animal.setRaca(raca);
            animal.setIdade(idade);
            animal.setPorte(porte);
            animal.setDescricao(descricao);
            animal.setFotoUri(fotoPet);
            DataManager.getInstance().atualizarAnimal(animal);
            Toast.makeText(this, "Pet atualizado com sucesso!", Toast.LENGTH_SHORT).show();
        } else {
            // cadastra o pet
            Animal novoAnimal = new Animal(nome, especie, raca, idade, porte, descricao, tutorLogado);
            novoAnimal.setFotoUri(fotoPet);
            final View btn = findViewById(R.id.btnSalvarPet);
            btn.setEnabled(false);
            DataManager.getInstance().criarAnimal(novoAnimal, new DataManager.Resultado() {
                @Override
                public void ok() {
                    Toast.makeText(CadastroAnimalActivity.this, "Pet cadastrado com sucesso!",
                            Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void erro(String mensagem) {
                    btn.setEnabled(true);
                    Toast.makeText(CadastroAnimalActivity.this, mensagem, Toast.LENGTH_LONG).show();
                }
            });
            return;
        }

        finish();
    }
}
