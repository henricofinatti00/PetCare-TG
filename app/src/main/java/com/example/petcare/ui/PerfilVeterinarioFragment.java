package com.example.petcare.ui;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Clinica;
import com.example.petcare.model.SolicitacaoVinculo;
import com.example.petcare.model.Veterinario;
import com.example.petcare.util.FotoUtils;
import com.google.android.material.imageview.ShapeableImageView;

import java.util.ArrayList;
import java.util.List;

// aba Perfil do veterinário
public class PerfilVeterinarioFragment extends Fragment {

    private ShapeableImageView imgFoto;
    private TextView txtNomeHeader, txtCrmvHeader;
    private EditText edtNome, edtIdade, edtEspecialidade;
    private RadioGroup rgAtuacao;
    private RadioButton rbClinica, rbAutonomo;

    private View cardClinica, cardSolicitacoes;
    private TextView txtStatusClinica, txtNomeClinicaVinculada, txtResponsavelPor;
    private Button btnVincular, btnCancelarVinculo;
    private LinearLayout containerSolicitacoes;

    private boolean carregando = false;

    private final ActivityResultLauncher<String> seletorImagem =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                final Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
                if (vet == null) return;
                FotoUtils.converter(requireContext(), uri, new FotoUtils.Resultado() {
                    @Override
                    public void pronto(String foto) {
                        vet.setFotoUri(foto);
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
        return inflater.inflate(R.layout.fragment_perfil_veterinario, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        imgFoto = view.findViewById(R.id.imgFotoVet);
        txtNomeHeader = view.findViewById(R.id.txtNomeVetPerfil);
        txtCrmvHeader = view.findViewById(R.id.txtCrmvVetPerfil);
        edtNome = view.findViewById(R.id.edtNomePerfilVet);
        edtIdade = view.findViewById(R.id.edtIdadePerfilVet);
        edtEspecialidade = view.findViewById(R.id.edtEspecialidadePerfilVet);
        rgAtuacao = view.findViewById(R.id.rgAtuacao);
        rbClinica = view.findViewById(R.id.rbClinica);
        rbAutonomo = view.findViewById(R.id.rbAutonomo);

        cardClinica = view.findViewById(R.id.cardClinica);
        cardSolicitacoes = view.findViewById(R.id.cardSolicitacoes);
        txtStatusClinica = view.findViewById(R.id.txtStatusClinica);
        txtNomeClinicaVinculada = view.findViewById(R.id.txtNomeClinicaVinculada);
        txtResponsavelPor = view.findViewById(R.id.txtResponsavelPor);
        btnVincular = view.findViewById(R.id.btnVincularClinica);
        btnCancelarVinculo = view.findViewById(R.id.btnCancelarVinculo);
        containerSolicitacoes = view.findViewById(R.id.containerSolicitacoes);

        imgFoto.setOnClickListener(v -> seletorImagem.launch("image/*"));

        rgAtuacao.setOnCheckedChangeListener((group, checkedId) -> {
            if (!carregando) atualizarCardClinica();
        });

        btnVincular.setOnClickListener(v -> escolherClinica());
        btnCancelarVinculo.setOnClickListener(v -> cancelarOuDesvincular());
        view.findViewById(R.id.btnSalvarPerfilVet).setOnClickListener(v -> salvarPerfil());
    }

    @Override
    public void onResume() {
        super.onResume();
        carregarPerfil();

        // busca pedidos de vínculo novos
        DataManager.getInstance().sincronizar(new DataManager.Resultado() {
            @Override
            public void ok() {
                if (!isAdded()) return;
                atualizarCardClinica();
                atualizarSolicitacoesRecebidas();
                avisarActivity();
            }

            @Override
            public void erro(String mensagem) {
            }
        });
    }

    // Carregar

    private void carregarPerfil() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) {
            Toast.makeText(requireContext(), "Nenhum veterinário logado", Toast.LENGTH_SHORT).show();
            return;
        }

        txtNomeHeader.setText("Dr(a). " + vet.getNome());
        txtCrmvHeader.setText("CRMV: " + vet.getCrmv());

        FotoUtils.mostrar(imgFoto, vet.getFotoUri());

        carregando = true;
        edtNome.setText(vet.getNome());
        edtIdade.setText(vet.getIdade() > 0 ? String.valueOf(vet.getIdade()) : "");
        edtEspecialidade.setText(vet.getEspecialidade() == null ? "" : vet.getEspecialidade());
        rgAtuacao.check(vet.isTrabalhaEmClinica() ? R.id.rbClinica : R.id.rbAutonomo);
        carregando = false;

        atualizarCardClinica();
        atualizarSolicitacoesRecebidas();
        avisarActivity();
    }

    // Salvar

    private void salvarPerfil() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) return;

        String nome = edtNome.getText().toString().trim();
        String idadeStr = edtIdade.getText().toString().trim();
        String especialidade = edtEspecialidade.getText().toString().trim();

        if (nome.isEmpty()) {
            Toast.makeText(requireContext(), "Informe o nome", Toast.LENGTH_SHORT).show();
            return;
        }

        int idade = 0;
        if (!idadeStr.isEmpty()) {
            try {
                idade = Integer.parseInt(idadeStr);
            } catch (NumberFormatException e) {
                idade = -1;
            }
            if (idade < 18 || idade > 120) {
                Toast.makeText(requireContext(), "Idade inválida", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        boolean emClinica = rbClinica.isChecked();

        vet.setNome(nome);
        vet.setIdade(idade);
        vet.setEspecialidade(especialidade);
        vet.setTrabalhaEmClinica(emClinica);
        DataManager.getInstance().salvarPerfilVeterinario(vet);

        // virou autônomo: cancela pedido ou vínculo
        if (!emClinica) {
            DataManager.getInstance().removerVinculo(vet);
        }

        Toast.makeText(requireContext(), "Perfil salvo!", Toast.LENGTH_SHORT).show();
        carregarPerfil();
    }

    // Vínculo com clínica

    private void atualizarCardClinica() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) return;

        DataManager dm = DataManager.getInstance();
        boolean emClinica = rbClinica.isChecked();
        cardClinica.setVisibility(emClinica ? View.VISIBLE : View.GONE);
        if (!emClinica) return;

        Clinica vinculada = vet.getClinicaVinculada();
        SolicitacaoVinculo solicitacao = dm.getSolicitacaoDoVeterinario(vet);

        txtNomeClinicaVinculada.setVisibility(View.GONE);
        btnVincular.setVisibility(View.GONE);
        btnCancelarVinculo.setVisibility(View.GONE);

        if (vinculada != null) {
            // Aprovado: a clínica aparece no perfil
            txtStatusClinica.setText("Vinculado à clínica:");
            txtNomeClinicaVinculada.setText(vinculada.getNome() + "\n" + vinculada.getEnderecoCompleto());
            txtNomeClinicaVinculada.setVisibility(View.VISIBLE);
            btnCancelarVinculo.setText("Desvincular");
            btnCancelarVinculo.setVisibility(View.VISIBLE);

        } else if (solicitacao != null && solicitacao.getStatus() == SolicitacaoVinculo.Status.PENDENTE) {
            // pendente: clínica ainda não aparece vinculada
            txtStatusClinica.setText("Aguardando aprovação de "
                    + solicitacao.getClinica().getNome() + ".");
            btnCancelarVinculo.setText("Cancelar solicitação");
            btnCancelarVinculo.setVisibility(View.VISIBLE);

        } else if (solicitacao != null && solicitacao.getStatus() == SolicitacaoVinculo.Status.RECUSADA) {
            txtStatusClinica.setText("A clínica " + solicitacao.getClinica().getNome()
                    + " recusou o vínculo. Você pode pedir para outra clínica.");
            btnVincular.setVisibility(View.VISIBLE);

        } else {
            txtStatusClinica.setText("Você ainda não está vinculado a nenhuma clínica.");
            btnVincular.setVisibility(View.VISIBLE);
        }

        // Clínicas que o próprio veterinário cadastrou
        List<Clinica> minhas = dm.getClinicasDoVeterinario(vet);
        if (minhas.isEmpty()) {
            txtResponsavelPor.setVisibility(View.GONE);
        } else {
            StringBuilder sb = new StringBuilder("Responsável por: ");
            for (int i = 0; i < minhas.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(minhas.get(i).getNome());
            }
            txtResponsavelPor.setText(sb.toString());
            txtResponsavelPor.setVisibility(View.VISIBLE);
        }
    }

    private void escolherClinica() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) return;

        // Não lista as clínicas que ele mesmo cadastrou
        final List<Clinica> disponiveis = new ArrayList<>();
        for (Clinica c : DataManager.getInstance().getClinicas()) {
            if (c.getResponsavel() != vet) disponiveis.add(c);
        }

        if (disponiveis.isEmpty()) {
            Toast.makeText(requireContext(),
                    "Ainda não há clínicas cadastradas para vincular.", Toast.LENGTH_LONG).show();
            return;
        }

        // lista com nome e endereço da clínica
        ArrayAdapter<Clinica> adapter = new ArrayAdapter<Clinica>(requireContext(),
                R.layout.item_escolha_clinica, disponiveis) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View item = convertView != null ? convertView
                        : LayoutInflater.from(getContext()).inflate(R.layout.item_escolha_clinica, parent, false);
                Clinica c = getItem(position);
                ((TextView) item.findViewById(R.id.txtNomeClinicaItem)).setText(c.getNome());
                ((TextView) item.findViewById(R.id.txtEnderecoClinicaItem)).setText(c.getEnderecoCompleto());
                return item;
            }
        };

        new AlertDialog.Builder(requireContext(), R.style.DialogoPetCare)
                .setTitle("Escolha a clínica")
                .setAdapter(adapter, (dialog, which) -> {
                    Clinica escolhida = disponiveis.get(which);
                    vet.setTrabalhaEmClinica(true);
                    DataManager.getInstance().solicitarVinculo(vet, escolhida);
                    Toast.makeText(requireContext(),
                            "Solicitação enviada para " + escolhida.getNome(),
                            Toast.LENGTH_LONG).show();
                    atualizarCardClinica();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void cancelarOuDesvincular() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) return;

        DataManager.getInstance().removerVinculo(vet);
        atualizarCardClinica();
    }

    // pedidos recebidos (lado da clínica)

    private void atualizarSolicitacoesRecebidas() {
        Veterinario vet = DataManager.getInstance().getVeterinarioLogado();
        if (vet == null) return;

        final DataManager dm = DataManager.getInstance();
        List<SolicitacaoVinculo> pedidos = dm.getSolicitacoesParaResponsavel(vet);

        containerSolicitacoes.removeAllViews();
        cardSolicitacoes.setVisibility(pedidos.isEmpty() ? View.GONE : View.VISIBLE);

        for (SolicitacaoVinculo pedido : pedidos) {
            View item = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_solicitacao_vinculo, containerSolicitacoes, false);

            Veterinario solicitante = pedido.getVeterinario();
            ((TextView) item.findViewById(R.id.txtSolicitacao)).setText(
                    "Dr(a). " + solicitante.getNome() + " (CRMV " + solicitante.getCrmv() + ")"
                            + " quer se vincular à clínica " + pedido.getClinica().getNome() + ".");

            item.findViewById(R.id.btnAprovar).setOnClickListener(v -> {
                dm.aprovarVinculo(pedido);
                Toast.makeText(requireContext(), "Vínculo aprovado", Toast.LENGTH_SHORT).show();
                atualizarSolicitacoesRecebidas();
                avisarActivity();
            });

            item.findViewById(R.id.btnRecusar).setOnClickListener(v -> {
                dm.recusarVinculo(pedido);
                Toast.makeText(requireContext(), "Vínculo recusado", Toast.LENGTH_SHORT).show();
                atualizarSolicitacoesRecebidas();
                avisarActivity();
            });

            containerSolicitacoes.addView(item);
        }
    }

    private void avisarActivity() {
        if (getActivity() instanceof HomeVeterinarioActivity) {
            ((HomeVeterinarioActivity) getActivity()).atualizarBadgePerfil();
        }
    }
}
