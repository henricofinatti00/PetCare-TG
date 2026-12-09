package com.example.petcare.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Animal;
import com.example.petcare.model.Avaliacao;
import com.example.petcare.net.Api;
import com.example.petcare.model.Clinica;
import com.example.petcare.model.Veterinario;
import com.example.petcare.util.HorarioUtils;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

// popup da clínica aberto pelo pin do mapa
public class ClinicaBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_CHAVE = "chave";
    private static final String ARG_NOME = "nome";
    private static final String ARG_ENDERECO = "endereco";
    private static final String ARG_HORARIO = "horario";
    private static final String ARG_TELEFONE = "telefone";

    private static final Locale PT_BR = new Locale("pt", "BR");

    private String chave, nome, endereco, horario, telefone;

    private LinearLayout layoutPerfil, layoutRelatos, layoutAvaliar, layoutAvaliacoesFora, layoutAvaliacoesApp, containerChips, containerComentarios;
    private TextView txtNota, txtEndereco, txtHorario, txtNotaPrecos, txtNotaClareza, txtSemRelatos;
    private final RatingBar[] ratingsCategoria = new RatingBar[Avaliacao.QTD_CATEGORIAS];
    private RatingBar ratingResumo;
    private LinearLayout layoutResumo, containerCategoriasResumo, containerCategoriasForm;
    private TextView txtResumoClinica, txtResumoMedia, txtResumoTotal, txtTituloComentarios, txtSubtituloAvaliar;
    private EditText edtComentario;
    private Button btnEnviar;
    private TabLayout tabsRelatos;

    public static ClinicaBottomSheet novo(String chave, String nome, String endereco,
                                          String horario, String telefone) {
        ClinicaBottomSheet sheet = new ClinicaBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_CHAVE, chave);
        args.putString(ARG_NOME, nome);
        args.putString(ARG_ENDERECO, endereco);
        args.putString(ARG_HORARIO, horario);
        args.putString(ARG_TELEFONE, telefone);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = requireArguments();
        chave = args.getString(ARG_CHAVE, "");
        nome = args.getString(ARG_NOME, "");
        endereco = args.getString(ARG_ENDERECO, "");
        horario = args.getString(ARG_HORARIO, "");
        telefone = args.getString(ARG_TELEFONE, "");
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_clinica, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ((TextView) view.findViewById(R.id.txtNomeClinicaSheet)).setText(nome);
        layoutPerfil = view.findViewById(R.id.layoutPerfilClinica);
        layoutRelatos = view.findViewById(R.id.layoutRelatosClinica);
        containerChips = view.findViewById(R.id.containerChips);
        containerComentarios = view.findViewById(R.id.containerComentarios);
        layoutAvaliar = view.findViewById(R.id.layoutAvaliarClinica);
        layoutAvaliacoesFora = view.findViewById(R.id.layoutAvaliacoesFora);
        layoutAvaliacoesApp = view.findViewById(R.id.layoutAvaliacoesApp);
        tabsRelatos = view.findViewById(R.id.tabsRelatos);
        txtNota = view.findViewById(R.id.txtNotaClinica);
        txtEndereco = view.findViewById(R.id.txtEnderecoClinica);
        txtHorario = view.findViewById(R.id.txtHorarioClinica);
        txtNotaPrecos = view.findViewById(R.id.txtNotaPrecos);
        txtNotaClareza = view.findViewById(R.id.txtNotaClareza);
        txtSemRelatos = view.findViewById(R.id.txtSemRelatos);
        layoutResumo = view.findViewById(R.id.layoutResumoAvaliacoes);
        containerCategoriasResumo = view.findViewById(R.id.containerCategoriasResumo);
        containerCategoriasForm = view.findViewById(R.id.containerCategoriasForm);
        txtResumoClinica = view.findViewById(R.id.txtResumoClinica);
        txtResumoMedia = view.findViewById(R.id.txtResumoMedia);
        txtResumoTotal = view.findViewById(R.id.txtResumoTotal);
        txtTituloComentarios = view.findViewById(R.id.txtTituloComentarios);
        txtSubtituloAvaliar = view.findViewById(R.id.txtSubtituloAvaliar);
        ratingResumo = view.findViewById(R.id.ratingResumo);
        montarFormularioDeCategorias();
        edtComentario = view.findViewById(R.id.edtComentarioClinica);
        btnEnviar = view.findViewById(R.id.btnEnviarAvaliacao);

        if (getDialog() != null && getDialog().getWindow() != null) {
            getDialog().getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        view.findViewById(R.id.btnHistoricoOrcamentos).setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), HistoricoOrcamentosActivity.class);
            i.putExtra(HistoricoOrcamentosActivity.EXTRA_CHAVE, chave);
            i.putExtra(HistoricoOrcamentosActivity.EXTRA_NOME, nome);
            startActivity(i);
        });
        view.findViewById(R.id.btnLigarClinica).setOnClickListener(v -> contatar());
        view.findViewById(R.id.btnVerRelatos).setOnClickListener(v -> mostrarTela(TELA_RELATOS));
        view.findViewById(R.id.btnDenunciarClinica).setOnClickListener(v -> denunciar());
        view.findViewById(R.id.btnVoltarPerfil).setOnClickListener(v -> mostrarTela(TELA_PERFIL));
        view.findViewById(R.id.btnVoltarRelatos).setOnClickListener(v -> mostrarTela(TELA_RELATOS));
        view.findViewById(R.id.btnAvaliar).setOnClickListener(v -> abrirAvaliar());
        view.findViewById(R.id.btnAvaliacoesFora).setOnClickListener(v -> abrirAvaliacoesFora());

        tabsRelatos.addTab(tabsRelatos.newTab().setText("Avaliações de Fora"));
        tabsRelatos.addTab(tabsRelatos.newTab().setText("Avaliações do App"));
        tabsRelatos.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                boolean fora = tab.getPosition() == 0;
                layoutAvaliacoesFora.setVisibility(fora ? View.VISIBLE : View.GONE);
                layoutAvaliacoesApp.setVisibility(fora ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        TabLayout.Tab inicial = tabsRelatos.getTabAt(1); // começa nas avaliações do app
        if (inicial != null) inicial.select();
        btnEnviar.setOnClickListener(v -> enviarAvaliacao());

        preencherPerfil();
        preencherRelatos();
    }

    @Override
    public void onStart() {
        super.onStart();

        if (getDialog() instanceof BottomSheetDialog) {
            View sheet = ((BottomSheetDialog) getDialog())
                    .findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (txtNota != null) preencherPerfil(); // atualiza ao voltar de outra tela
    }

    private static final int TELA_PERFIL = 0, TELA_RELATOS = 1, TELA_AVALIAR = 2;

    private void mostrarTela(int tela) {
        layoutPerfil.setVisibility(tela == TELA_PERFIL ? View.VISIBLE : View.GONE);
        layoutRelatos.setVisibility(tela == TELA_RELATOS ? View.VISIBLE : View.GONE);
        layoutAvaliar.setVisibility(tela == TELA_AVALIAR ? View.VISIBLE : View.GONE);
    }

    // Perfil

    private void preencherPerfil() {
        DataManager dm = DataManager.getInstance();

        txtEndereco.setText(endereco.isEmpty() ? "Endereço não informado" : endereco);

        // Nota geral
        List<Avaliacao> lista = dm.getAvaliacoes(chave);
        if (lista.isEmpty()) {
            txtNota.setText("Ainda sem avaliações");
        } else {
            int n = lista.size();
            txtNota.setText(String.format(PT_BR, "★ %.1f  ·  %d %s",
                    dm.getMediaNota(chave), n, n == 1 ? "avaliação" : "avaliações"));
        }

        // chips: situação, 24h e origem
        containerChips.removeAllViews();
        HorarioUtils.Agenda agenda = horario.isEmpty() ? null : HorarioUtils.analisar(horario);
        if (agenda != null) {
            boolean aberta = agenda.estaAberto();
            adicionarChip(aberta ? "Aberta agora" : "Fechada agora",
                    aberta ? R.color.status_aberto : R.color.status_fechado);
        }
        if (horario.toLowerCase(PT_BR).contains("24 horas")) {
            adicionarChip("24h", R.color.blue_primary);
        }
        adicionarChip(dm.getClinicaPorChave(chave) != null ? "PetCare" : "OpenStreetMap",
                R.color.blue_primary);

        // horário de hoje e da semana
        if (horario.isEmpty()) {
            txtHorario.setText("Horário não informado");
        } else if (agenda != null) {
            txtHorario.setText(agenda.resumoDeHoje() + "\n\n" + horario + "\n(horário de Brasília)");
        } else {
            txtHorario.setText(horario);
        }

        // O que os tutores relatam
        txtNotaPrecos.setText(formatarMedia(dm.getMediaCategoria(chave, 4)));      // Transparência e custos
        txtNotaClareza.setText(formatarMedia(dm.getMediaCategoria(chave, 5)));     // Responsabilidade e confiança
    }

    private String formatarMedia(double media) {
        return media == 0 ? "Sem avaliações" : String.format(PT_BR, "%.1f/5", media);
    }

    private void adicionarChip(String texto, int corRes) {
        TextView chip = new TextView(requireContext());
        chip.setText(texto);
        chip.setTextSize(12);
        chip.setTextColor(ContextCompat.getColor(requireContext(), corRes));
        chip.setBackgroundResource(R.drawable.bg_chip);
        float d = getResources().getDisplayMetrics().density;
        chip.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (4 * d));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd((int) (6 * d));
        containerChips.addView(chip, lp);
    }

    // Ações

    // Contatar: abre o chat com a clínica
    private void contatar() {
        if (DataManager.getInstance().getTipoUsuarioLogado() == null) {
            Toast.makeText(requireContext(), "Faça login para enviar mensagem", Toast.LENGTH_SHORT).show();
            return;
        }
        if (chave.startsWith("app:")) {
            if (DataManager.getInstance().getTipoUsuarioLogado() != DataManager.TipoUsuario.TUTOR) {
                abrirChat(null); // veterinário não escolhe pets
                return;
            }
            // tutor: abre o atendimento aberto ou escolhe os animais
            Api.get("/clinicas/" + chave + "/mensagens", new Api.Callback() {
                @Override
                public void sucesso(Object json) {
                    if (!isAdded()) return;
                    boolean aberto = json instanceof JSONObject && !((JSONObject) json).isNull("status");
                    if (aberto) abrirChat(null);
                    else escolherAnimais();
                }

                @Override
                public void falha(int status, String mensagem) {
                    if (isAdded()) Toast.makeText(requireContext(), mensagem, Toast.LENGTH_LONG).show();
                }
            });
        } else {
            // clínica do mapa: sem chat, abre o discador
            Toast.makeText(requireContext(),
                    "Essa clínica ainda não usa o PetCare. Abrindo o discador.", Toast.LENGTH_SHORT).show();
            ligar();
        }
    }

    // abre o chat (animais só no 1º envio)
    private void abrirChat(long[] animais) {
        Intent i = new Intent(requireContext(), ChatActivity.class);
        i.putExtra(ChatActivity.EXTRA_CAMINHO, "/clinicas/" + chave + "/mensagens");
        i.putExtra(ChatActivity.EXTRA_TITULO, nome);
        if (animais != null) i.putExtra(ChatActivity.EXTRA_ANIMAIS, animais);
        startActivity(i);
    }

    // tutor marca os pets da consulta
    private void escolherAnimais() {
        DataManager dm = DataManager.getInstance();
        final List<Animal> pets = dm.getAnimaisDoTutor(dm.getTutorLogado());
        if (pets.isEmpty()) {
            Toast.makeText(requireContext(),
                    "Cadastre seus pets no perfil para informar o animal da consulta da próxima vez.",
                    Toast.LENGTH_LONG).show();
            abrirChat(null);
            return;
        }

        final String[] nomes = new String[pets.size()];
        final boolean[] marcados = new boolean[pets.size()];
        for (int i = 0; i < nomes.length; i++) {
            nomes[i] = pets.get(i).getNome() + " (" + pets.get(i).getEspecie() + ")";
        }

        final AlertDialog dialogo = new AlertDialog.Builder(requireContext(), R.style.DialogoPetCare)
                .setTitle("Para qual animal é a consulta? Pode marcar mais de um.")
                .setMultiChoiceItems(nomes, marcados, (d, posicao, marcado) -> {
                    marcados[posicao] = marcado;
                    boolean algum = false;
                    for (boolean m : marcados) algum |= m;
                    Button ok = ((AlertDialog) d).getButton(AlertDialog.BUTTON_POSITIVE);
                    if (ok != null) ok.setEnabled(algum);
                })
                .setPositiveButton("Continuar", (d, w) -> {
                    int qtd = 0;
                    for (boolean m : marcados) if (m) qtd++;
                    long[] ids = new long[qtd];
                    int k = 0;
                    for (int i = 0; i < marcados.length; i++) {
                        if (marcados[i]) ids[k++] = pets.get(i).getServerId();
                    }
                    abrirChat(ids);
                })
                .setNegativeButton("Cancelar", null)
                .create();
        dialogo.setOnShowListener(d -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false)); // exige 1 marcado
        dialogo.show();
    }

    private void ligar() {
        String numero = telefone.replaceAll("[^0-9+]", "");
        if (numero.isEmpty()) {
            Toast.makeText(requireContext(), "Telefone não informado", Toast.LENGTH_SHORT).show();
            return;
        }
        // ACTION_DIAL só abre o discador, não precisa de permissão
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + numero)));
    }

    private void denunciar() {
        DataManager dm = DataManager.getInstance();
        if (dm.getTipoUsuarioLogado() == null) {
            Toast.makeText(requireContext(), "Faça login para denunciar", Toast.LENGTH_SHORT).show();
            return;
        }

        EditText edtMotivo = new EditText(requireContext());
        edtMotivo.setHint("Conte o que aconteceu");
        edtMotivo.setMinLines(3);
        edtMotivo.setGravity(android.view.Gravity.TOP);
        float d = getResources().getDisplayMetrics().density;
        int m = (int) (20 * d);
        edtMotivo.setPadding(m, m / 2, m, m / 2);

        new AlertDialog.Builder(requireContext())
                .setTitle("Denunciar clínica")
                .setView(edtMotivo)
                .setPositiveButton("Enviar", (dialog, which) -> {
                    String motivo = edtMotivo.getText().toString().trim();
                    if (motivo.isEmpty()) {
                        Toast.makeText(requireContext(), "Escreva o motivo da denúncia",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dm.denunciarClinica(chave, motivo);
                    Toast.makeText(requireContext(), "Denúncia registrada", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // Relatos e avaliação

    // cria as 6 linhas do formulário
    private void montarFormularioDeCategorias() {
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        containerCategoriasForm.removeAllViews();
        for (int c = 0; c < Avaliacao.QTD_CATEGORIAS; c++) {
            View linha = inflater.inflate(R.layout.item_categoria_avaliacao, containerCategoriasForm, false);
            ((TextView) linha.findViewById(R.id.txtTituloCategoria)).setText(Avaliacao.TITULOS[c]);
            ((TextView) linha.findViewById(R.id.txtDescricaoCategoria)).setText(Avaliacao.DESCRICOES[c]);
            final TextView valor = linha.findViewById(R.id.txtValorCategoria);
            RatingBar rb = linha.findViewById(R.id.ratingCategoria);
            rb.setOnRatingBarChangeListener((barra, nota, usuario) -> valor.setText((int) nota + "/5"));
            ratingsCategoria[c] = rb;
            containerCategoriasForm.addView(linha);
        }
    }

    // aba avaliações do app
    private void preencherRelatos() {
        DataManager dm = DataManager.getInstance();
        List<Avaliacao> lista = dm.getAvaliacoes(chave);
        boolean temAvaliacoes = !lista.isEmpty();

        txtSemRelatos.setVisibility(temAvaliacoes ? View.GONE : View.VISIBLE);
        layoutResumo.setVisibility(temAvaliacoes ? View.VISIBLE : View.GONE);

        if (temAvaliacoes) {
            int n = lista.size();
            double media = dm.getMediaNota(chave);
            txtResumoClinica.setText(nome);
            txtResumoMedia.setText(String.format(PT_BR, "%.1f", media));
            ratingResumo.setRating((float) media);
            txtResumoTotal.setText(n == 1 ? "Baseado em 1 avaliação" : "Baseado em " + n + " avaliações");

            LayoutInflater inflater = LayoutInflater.from(requireContext());
            containerCategoriasResumo.removeAllViews();
            for (int c = 0; c < Avaliacao.QTD_CATEGORIAS; c++) {
                double m = dm.getMediaCategoria(chave, c);
                View linha = inflater.inflate(R.layout.item_categoria_resumo, containerCategoriasResumo, false);
                ((TextView) linha.findViewById(R.id.txtNomeCategoriaResumo)).setText(Avaliacao.TITULOS_RESUMO[c]);
                ((TextView) linha.findViewById(R.id.txtValorCategoriaResumo))
                        .setText(String.format(PT_BR, "%.1f/5", m));
                ((ProgressBar) linha.findViewById(R.id.barraCategoriaResumo)).setProgress((int) Math.round(m * 10));
                containerCategoriasResumo.addView(linha);
            }
        }

        containerComentarios.removeAllViews();
        int mostrados = 0;
        for (int i = lista.size() - 1; i >= 0; i--) { // mais recentes primeiro
            Avaliacao a = lista.get(i);
            if (a.getComentario().isEmpty()) continue;

            TextView tv = new TextView(requireContext());
            tv.setText(String.format(PT_BR, "%s  ★ %.1f\n%s", a.getAutorNome(), a.getMedia(), a.getComentario()));
            tv.setTextSize(14);
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.gray_text));
            tv.setPadding(0, 14, 0, 0);
            containerComentarios.addView(tv);
            mostrados++;
        }
        txtTituloComentarios.setVisibility(mostrados > 0 ? View.VISIBLE : View.GONE);
    }

    // botão Avaliar: abre o formulário
    private void abrirAvaliar() {
        DataManager dm = DataManager.getInstance();
        Clinica daApp = dm.getClinicaPorChave(chave);
        Veterinario vet = dm.getVeterinarioLogado();

        if (dm.getTipoUsuarioLogado() == null) {
            Toast.makeText(requireContext(), "Faça login para avaliar", Toast.LENGTH_SHORT).show();
            return;
        }
        if (daApp != null && vet != null && daApp.getResponsavel() == vet) {
            Toast.makeText(requireContext(), "Você não pode avaliar a sua própria clínica.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // se já avaliou, abre com a avaliação anterior
        Avaliacao minha = dm.getAvaliacaoDoUsuario(chave);
        for (int c = 0; c < Avaliacao.QTD_CATEGORIAS; c++) {
            ratingsCategoria[c].setRating(minha != null ? minha.getNota(c) : 0);
        }
        edtComentario.setText(minha != null ? minha.getComentario() : "");
        txtSubtituloAvaliar.setText(nome);
        mostrarTela(TELA_AVALIAR);
    }

    // avaliações de fora: abre o Google Maps
    private void abrirAvaliacoesFora() {
        String consulta = (nome + " " + endereco).trim();
        Uri uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(consulta));
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "Não foi possível abrir o Google Maps", Toast.LENGTH_SHORT).show();
        }
    }

    private void enviarAvaliacao() {
        int[] notas = new int[Avaliacao.QTD_CATEGORIAS];
        for (int c = 0; c < notas.length; c++) {
            notas[c] = (int) ratingsCategoria[c].getRating();
            if (notas[c] < 1) {
                Toast.makeText(requireContext(), "Avalie todas as categorias de 1 a 5 estrelas",
                        Toast.LENGTH_SHORT).show();
                return;
            }
        }

        DataManager.getInstance().avaliarClinica(chave, notas, edtComentario.getText().toString().trim());

        Toast.makeText(requireContext(), "Avaliação enviada. Obrigado!", Toast.LENGTH_SHORT).show();

        preencherPerfil();
        preencherRelatos();
        mostrarTela(TELA_RELATOS); // volta para a lista, já com a avaliação nova
    }
}
