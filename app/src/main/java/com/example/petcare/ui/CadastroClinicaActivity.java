package com.example.petcare.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Clinica;
import com.example.petcare.model.Veterinario;
import com.example.petcare.util.CepUtils;
import com.google.android.material.chip.Chip;
import com.google.android.material.tabs.TabLayout;
import org.json.JSONObject;
import org.json.JSONArray;
import com.example.petcare.net.Api;
import androidx.appcompat.app.AlertDialog;
import com.example.petcare.model.ItemOrcamento;
import com.example.petcare.model.ItemOrcamento.Categoria;

import android.view.LayoutInflater;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

// cadastro e edição de clínica
public class CadastroClinicaActivity extends AppCompatActivity {

    public static final String EXTRA_CLINICA_CHAVE = "extra_clinica_chave";
    // abre direto na aba de preços
    public static final String EXTRA_ABRIR_PRECOS = "extra_abrir_precos";

    // mesma ordem do HorarioUtils
    private static final int[] CHIPS_DIAS = {
            R.id.chipSeg, R.id.chipTer, R.id.chipQua, R.id.chipQui,
            R.id.chipSex, R.id.chipSab, R.id.chipDom
    };

    // 00:00 até 23:59
    private static final Pattern HORA_VALIDA = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");

    private EditText edtNome, edtEndereco, edtNumero, edtCep, edtTelefone, edtAbertura, edtFechamento;
    private String numeroDigitado = ""; // número a gravar
    private CheckBox chkAberto24h;
    private View layoutHorarios, txtDiasFuncionamento, chipGroupDias;
    private TextView txtTitulo;
    private Button btnSalvar;

    // aba preços e orçamentos
    private TabLayout tabsClinica;
    private View layoutDados, layoutPrecos;
    private Spinner spnCategoriaPreco;
    private EditText edtDescricaoPreco, edtValorPreco;
    private LinearLayout containerPrecos;
    private TextView txtSemPrecos;

    // aba integrantes (só o responsável)
    private View layoutIntegrantes;
    private LinearLayout containerIntegrantes;
    private TextView txtSemIntegrantes;
    private final List<ItemOrcamento> precos = new ArrayList<>();

    private Clinica clinicaEdicao; // null = cadastro novo

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handlerUi = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastro_clinica);

        txtTitulo = findViewById(R.id.txtTituloCadastroClinica);
        edtNome = findViewById(R.id.edtNomeClinica);
        edtEndereco = findViewById(R.id.edtEnderecoClinica);
        edtNumero = findViewById(R.id.edtNumeroClinica);
        edtCep = findViewById(R.id.edtCepClinica);
        edtTelefone = findViewById(R.id.edtTelefoneClinica);
        edtAbertura = findViewById(R.id.edtAberturaClinica);
        edtFechamento = findViewById(R.id.edtFechamentoClinica);
        chkAberto24h = findViewById(R.id.chkAberto24h);
        layoutHorarios = findViewById(R.id.layoutHorarios);
        txtDiasFuncionamento = findViewById(R.id.txtDiasFuncionamento);
        chipGroupDias = findViewById(R.id.chipGroupDias);
        btnSalvar = findViewById(R.id.btnSalvarClinica);

        // abas: dados, preços e integrantes
        tabsClinica = findViewById(R.id.tabsClinica);
        layoutDados = findViewById(R.id.layoutDadosClinica);
        layoutPrecos = findViewById(R.id.layoutPrecosClinica);
        spnCategoriaPreco = findViewById(R.id.spnCategoriaPreco);
        edtDescricaoPreco = findViewById(R.id.edtDescricaoPreco);
        edtValorPreco = findViewById(R.id.edtValorPreco);
        containerPrecos = findViewById(R.id.containerPrecos);
        txtSemPrecos = findViewById(R.id.txtSemPrecos);
        layoutIntegrantes = findViewById(R.id.layoutIntegrantesClinica);
        containerIntegrantes = findViewById(R.id.containerIntegrantes);
        txtSemIntegrantes = findViewById(R.id.txtSemIntegrantes);

        tabsClinica.addTab(tabsClinica.newTab().setText("Dados"));
        tabsClinica.addTab(tabsClinica.newTab().setText("Preços e orçamentos"));
        tabsClinica.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int aba = tab.getPosition(); // 0 = dados, 1 = preços, 2 = integrantes
                layoutDados.setVisibility(aba == 0 ? View.VISIBLE : View.GONE);
                layoutPrecos.setVisibility(aba == 1 ? View.VISIBLE : View.GONE);
                layoutIntegrantes.setVisibility(aba == 2 ? View.VISIBLE : View.GONE);
                // desvincular grava na hora
                btnSalvar.setVisibility(aba == 2 ? View.GONE : View.VISIBLE);
                if (aba == 2) carregarIntegrantes();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        spnCategoriaPreco.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, Categoria.values()));
        findViewById(R.id.btnAdicionarPreco).setOnClickListener(v -> adicionarPreco());
        renderizarPrecos();
        if (getIntent().getBooleanExtra(EXTRA_ABRIR_PRECOS, false)) {
            TabLayout.Tab aba = tabsClinica.getTabAt(1);
            if (aba != null) aba.select();
        }

        // digita só números: 0830 vira 08:30
        edtAbertura.addTextChangedListener(new Mascara(2, ':', 4));
        edtFechamento.addTextChangedListener(new Mascara(2, ':', 4));
        edtCep.addTextChangedListener(new Mascara(5, '-', 8));

        chkAberto24h.setOnCheckedChangeListener((botao, marcado) -> aplicar24h(marcado));
        findViewById(R.id.btnLimparHorario).setOnClickListener(v -> limparHorario());

        String chave = getIntent().getStringExtra(EXTRA_CLINICA_CHAVE);
        if (chave != null) {
            Clinica clinica = DataManager.getInstance().getClinicaPorChave(chave);
            Veterinario vetLogado = DataManager.getInstance().getVeterinarioLogado();

            // Só o responsável pode editar a clínica
            if (clinica == null || vetLogado == null || clinica.getResponsavel() != vetLogado) {
                Toast.makeText(this, "Clínica não encontrada", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            clinicaEdicao = clinica;
            preencherParaEdicao(clinica);
            // só o responsável chega aqui
            tabsClinica.addTab(tabsClinica.newTab().setText("Integrantes"));
        }

        btnSalvar.setOnClickListener(v -> salvarClinica());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void preencherParaEdicao(Clinica clinica) {
        txtTitulo.setText("Editar Clínica");
        edtNome.setText(clinica.getNome());
        edtEndereco.setText(clinica.getEndereco());
        edtNumero.setText(clinica.getNumero());
        edtCep.setText(CepUtils.formatar(clinica.getCep()));
        edtTelefone.setText(clinica.getTelefone() == null ? "" : clinica.getTelefone().replaceAll("\\D", ""));

        precos.clear();
        precos.addAll(clinica.getPrecos());
        renderizarPrecos();

        if (clinica.isAberto24h()) {
            chkAberto24h.setChecked(true); // também trava os campos de hora
        } else {
            edtAbertura.setText(clinica.getHoraAbertura());
            edtFechamento.setText(clinica.getHoraFechamento());
        }

        if (!clinica.isAberto24h()) { // 24h vale para todos os dias
            boolean[] dias = clinica.getDiasAbertos();
            for (int i = 0; i < CHIPS_DIAS.length; i++) {
                ((Chip) findViewById(CHIPS_DIAS[i])).setChecked(dias[i]);
            }
        }
    }

    // Horário

    private void aplicar24h(boolean marcado) {
        // aberto 24h esconde abertura, fechamento e dias
        int visibilidade = marcado ? View.GONE : View.VISIBLE;
        layoutHorarios.setVisibility(visibilidade);
        txtDiasFuncionamento.setVisibility(visibilidade);
        chipGroupDias.setVisibility(visibilidade);
        if (marcado) {
            edtAbertura.setText("");
            edtFechamento.setText("");
            edtAbertura.setError(null);
            edtFechamento.setError(null);
            for (int id : CHIPS_DIAS) {
                ((Chip) findViewById(id)).setChecked(false);
            }
        }
    }

    private void limparHorario() {
        chkAberto24h.setChecked(false);
        edtAbertura.setText("");
        edtFechamento.setText("");
        edtAbertura.setError(null);
        edtFechamento.setError(null);
        for (int id : CHIPS_DIAS) {
            ((Chip) findViewById(id)).setChecked(false);
        }
    }

    private boolean[] lerDiasMarcados() {
        boolean[] dias = new boolean[7];
        for (int i = 0; i < CHIPS_DIAS.length; i++) {
            dias[i] = ((Chip) findViewById(CHIPS_DIAS[i])).isChecked();
        }
        return dias;
    }

    // Preços e orçamentos

    // Integrantes

    private void carregarIntegrantes() {
        if (clinicaEdicao == null || clinicaEdicao.getServerId() <= 0) return;
        Api.get("/clinicas/" + clinicaEdicao.getServerId() + "/integrantes", new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                if (isFinishing() || !(json instanceof JSONArray)) return;
                renderizarIntegrantes((JSONArray) json);
            }

            @Override
            public void falha(int status, String mensagem) {
                if (isFinishing()) return;
                txtSemIntegrantes.setText("Não foi possível carregar os integrantes.");
                txtSemIntegrantes.setVisibility(View.VISIBLE);
                Toast.makeText(CadastroClinicaActivity.this, mensagem, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderizarIntegrantes(JSONArray lista) {
        containerIntegrantes.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        int outros = 0;

        for (int i = 0; i < lista.length(); i++) {
            final JSONObject j = lista.optJSONObject(i);
            if (j == null) continue;
            boolean responsavel = j.optBoolean("responsavel", false);
            if (!responsavel) outros++;

            View linha = inflater.inflate(R.layout.item_integrante, containerIntegrantes, false);
            final String nome = "Dr(a). " + j.optString("nome");
            ((TextView) linha.findViewById(R.id.txtNomeIntegrante)).setText(nome);

            String crmv = j.isNull("crmv") ? "" : j.optString("crmv");
            String esp = j.isNull("especialidade") ? "" : j.optString("especialidade");
            String detalhe = (crmv.isEmpty() ? "" : "CRMV " + crmv) + (!crmv.isEmpty() && !esp.isEmpty() ? " · " : "") + esp;
            TextView txtDetalhe = linha.findViewById(R.id.txtDetalheIntegrante);
            txtDetalhe.setText(detalhe);
            txtDetalhe.setVisibility(detalhe.isEmpty() ? View.GONE : View.VISIBLE);

            int andamento = j.optInt("em_andamento", 0);
            String situacao = responsavel ? "Responsável pela clínica" : "";
            String atend = andamento == 0 ? "Nenhum atendimento em andamento"
                    : andamento + (andamento == 1 ? " atendimento em andamento" : " atendimentos em andamento");
            TextView txtSit = linha.findViewById(R.id.txtSituacaoIntegrante);
            txtSit.setText(situacao.isEmpty() ? atend : situacao + " · " + atend);

            View btn = linha.findViewById(R.id.btnDesvincularIntegrante);
            if (responsavel) {
                btn.setVisibility(View.GONE); // o responsável não pode ser desvinculado
            } else {
                final long vetId = j.optLong("veterinario_id");
                btn.setOnClickListener(v -> confirmarDesvinculo(vetId, nome));
            }
            containerIntegrantes.addView(linha);
        }

        txtSemIntegrantes.setText("Nenhum outro veterinário vinculado ainda.");
        txtSemIntegrantes.setVisibility(outros == 0 ? View.VISIBLE : View.GONE);
    }

    private void confirmarDesvinculo(final long vetId, String nome) {
        new AlertDialog.Builder(this, R.style.DialogoPetCare)
                .setTitle("Desvincular " + nome + "?")
                .setMessage("Ele deixa de fazer parte da clínica. Os atendimentos em andamento dele passam para "
                        + "outro integrante, e ele poderá pedir vínculo de novo depois.")
                .setPositiveButton("Desvincular", (d, w) -> desvincular(vetId))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void desvincular(long vetId) {
        Api.delete("/clinicas/" + clinicaEdicao.getServerId() + "/integrantes/" + vetId, new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                if (isFinishing()) return;
                Toast.makeText(CadastroClinicaActivity.this, "Veterinário desvinculado", Toast.LENGTH_SHORT).show();
                carregarIntegrantes();
            }

            @Override
            public void falha(int status, String mensagem) {
                if (!isFinishing()) Toast.makeText(CadastroClinicaActivity.this, mensagem, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void adicionarPreco() {
        String descricao = edtDescricaoPreco.getText().toString().trim();
        double valor = lerValor(edtValorPreco.getText().toString());

        if (descricao.isEmpty()) {
            edtDescricaoPreco.setError("Informe o serviço");
            edtDescricaoPreco.requestFocus();
            return;
        }
        if (valor <= 0) {
            edtValorPreco.setError("Informe um valor maior que zero");
            edtValorPreco.requestFocus();
            return;
        }

        Categoria categoria = (Categoria) spnCategoriaPreco.getSelectedItem();
        precos.add(new ItemOrcamento(categoria, descricao, valor, ""));
        edtDescricaoPreco.setText("");
        edtValorPreco.setText("");
        edtDescricaoPreco.requestFocus();
        renderizarPrecos();
    }

    private void renderizarPrecos() {
        containerPrecos.removeAllViews();
        txtSemPrecos.setVisibility(precos.isEmpty() ? View.VISIBLE : View.GONE);

        NumberFormat moeda = NumberFormat.getCurrencyInstance(new Locale("pt", "BR"));
        LayoutInflater inflater = LayoutInflater.from(this);
        for (final ItemOrcamento p : precos) {
            View linha = inflater.inflate(R.layout.item_preco_clinica, containerPrecos, false);
            ((TextView) linha.findViewById(R.id.txtDescricaoPreco)).setText(p.getDescricao());
            ((TextView) linha.findViewById(R.id.txtCategoriaPreco)).setText(p.getCategoria().getRotulo());
            ((TextView) linha.findViewById(R.id.txtValorPreco)).setText(moeda.format(p.getValor()));
            linha.findViewById(R.id.btnRemoverPreco).setOnClickListener(v -> {
                precos.remove(p);
                renderizarPrecos();
            });
            containerPrecos.addView(linha);
        }
    }

    // converte "120,50" em 120.5 (-1 se inválido)
    private static double lerValor(String texto) {
        String s = texto.trim().replace("R$", "").replace(" ", "");
        if (s.isEmpty()) return -1;
        if (s.contains(",")) s = s.replace(".", "").replace(",", ".");
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // Salvar

    private void salvarClinica() {
        // avisa se digitou serviço sem tocar em Adicionar
        if (!edtDescricaoPreco.getText().toString().trim().isEmpty()
                || !edtValorPreco.getText().toString().trim().isEmpty()) {
            Toast.makeText(this, "Toque em Adicionar para incluir o serviço digitado (ou apague os campos)",
                    Toast.LENGTH_LONG).show();
            TabLayout.Tab aba = tabsClinica.getTabAt(1);
            if (aba != null) aba.select();
            return;
        }

        final String nome = edtNome.getText().toString().trim();
        final String endereco = edtEndereco.getText().toString().trim();
        final String numero = edtNumero.getText().toString().trim();
        numeroDigitado = numero;
        final String cep = CepUtils.limpar(edtCep.getText().toString());
        final String telefone = edtTelefone.getText().toString().replaceAll("\\D", "");
        final String abertura = edtAbertura.getText().toString().trim();
        final String fechamento = edtFechamento.getText().toString().trim();
        final boolean aberto24h = chkAberto24h.isChecked();
        final boolean[] dias = aberto24h ? new boolean[]{true, true, true, true, true, true, true}
                : lerDiasMarcados(); // 24 horas vale para todos os dias

        if (nome.isEmpty() || endereco.isEmpty()) {
            Toast.makeText(this, "Preencha nome e endereço", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!CepUtils.valido(cep)) {
            edtCep.setError("O CEP tem 8 dígitos");
            edtCep.requestFocus();
            return;
        }

        if (!horarioValido(aberto24h, abertura, fechamento, dias)) {
            return;
        }

        // só busca a posição se for nova ou mudou
        boolean precisaLocalizar = clinicaEdicao == null
                || !cep.equals(clinicaEdicao.getCep())
                || !endereco.equals(clinicaEdicao.getEndereco())
                || !numero.equals(clinicaEdicao.getNumero())
                || (clinicaEdicao.getLatitude() == 0 && clinicaEdicao.getLongitude() == 0);

        if (!precisaLocalizar) {
            concluirSalvar(nome, endereco, cep, telefone, aberto24h, abertura, fechamento, dias,
                    clinicaEdicao.getLatitude(), clinicaEdicao.getLongitude());
            return;
        }

        // Descobre a posição no mapa em segundo plano
        btnSalvar.setEnabled(false);
        btnSalvar.setText("Localizando endereço...");

        executor.execute(() -> {
            try {
                CepUtils.Localizacao loc = CepUtils.localizar(cep, endereco, numero);
                handlerUi.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (loc.aproximada) {
                        Toast.makeText(this,
                                "Não achei a rua no mapa; o pin ficará no centro da cidade.",
                                Toast.LENGTH_LONG).show();
                    }
                    concluirSalvar(nome, endereco, cep, telefone, aberto24h, abertura, fechamento,
                            dias, loc.latitude, loc.longitude);
                });
            } catch (Exception e) {
                handlerUi.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    String motivo = e.getMessage() == null || e.getMessage().isEmpty()
                            ? "Não foi possível localizar o endereço" : e.getMessage();
                    btnSalvar.setEnabled(true);
                    btnSalvar.setText("Salvar");
                    edtCep.setError(motivo);
                    edtCep.requestFocus();
                    Toast.makeText(this, motivo, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    // horário opcional, mas precisa estar completo
    private boolean horarioValido(boolean aberto24h, String abertura, String fechamento,
                                  boolean[] dias) {
        boolean temDias = false;
        for (boolean d : dias) temDias |= d;

        boolean temAbertura = !abertura.isEmpty();
        boolean temFechamento = !fechamento.isEmpty();

        if (aberto24h) return true; // 24 horas já vale para todos os dias

        boolean algumHorario = temAbertura || temFechamento || temDias;
        if (!algumHorario) return true; // horário em branco: "não informado"

        if (!temDias) {
            Toast.makeText(this, "Marque ao menos um dia de funcionamento",
                    Toast.LENGTH_SHORT).show();
            return false;
        }

        if (!temAbertura || !temFechamento) {
            Toast.makeText(this,
                    "Informe abertura e fechamento, ou marque \"Aberto 24 horas\"",
                    Toast.LENGTH_LONG).show();
            return false;
        }

        if (!HORA_VALIDA.matcher(abertura).matches()) {
            edtAbertura.setError("Use de 00:00 a 23:59");
            edtAbertura.requestFocus();
            return false;
        }
        if (!HORA_VALIDA.matcher(fechamento).matches()) {
            edtFechamento.setError("Use de 00:00 a 23:59");
            edtFechamento.requestFocus();
            return false;
        }
        if (abertura.equals(fechamento)) {
            edtFechamento.setError("Igual à abertura. Para o dia todo, marque \"Aberto 24 horas\"");
            edtFechamento.requestFocus();
            return false;
        }
        return true;
    }

    private void concluirSalvar(String nome, String endereco, String cep, String telefone,
                                boolean aberto24h, String abertura, String fechamento,
                                boolean[] dias, double lat, double lon) {
        if (clinicaEdicao != null) {
            // Edita a clínica existente
            clinicaEdicao.setNome(nome);
            clinicaEdicao.setEndereco(endereco);
            clinicaEdicao.setNumero(numeroDigitado);
            clinicaEdicao.setCep(cep);
            clinicaEdicao.setTelefone(telefone);
            clinicaEdicao.setLatitude(lat);
            clinicaEdicao.setLongitude(lon);
            clinicaEdicao.setHorario(aberto24h, abertura, fechamento, dias);
            clinicaEdicao.setPrecos(precos);
            DataManager.getInstance().atualizarClinica(clinicaEdicao);
            Toast.makeText(this, "Clínica atualizada com sucesso!", Toast.LENGTH_SHORT).show();
        } else {
            // cadastra a clínica nova
            Veterinario vetLogado = DataManager.getInstance().getVeterinarioLogado();
            Clinica clinica = new Clinica(nome, endereco, telefone, lat, lon, vetLogado);
            clinica.setNumero(numeroDigitado);
            clinica.setCep(cep);
            clinica.setHorario(aberto24h, abertura, fechamento, dias);
            clinica.setPrecos(precos);

            btnSalvar.setEnabled(false);
            btnSalvar.setText("Salvando...");
            DataManager.getInstance().criarClinica(clinica, new DataManager.Resultado() {
                @Override
                public void ok() {
                    Toast.makeText(CadastroClinicaActivity.this, "Clínica cadastrada com sucesso!",
                            Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void erro(String mensagem) {
                    btnSalvar.setEnabled(true);
                    btnSalvar.setText("Salvar");
                    Toast.makeText(CadastroClinicaActivity.this, mensagem, Toast.LENGTH_LONG).show();
                }
            });
            return;
        }

        finish();
    }

    // Máscara de digitação

    // aceita só dígitos e põe o separador
    private static class Mascara implements TextWatcher {
        private final int posicaoSeparador;
        private final char separador;
        private final int maxDigitos;
        private boolean ajustando;

        Mascara(int posicaoSeparador, char separador, int maxDigitos) {
            this.posicaoSeparador = posicaoSeparador;
            this.separador = separador;
            this.maxDigitos = maxDigitos;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable e) {
            if (ajustando) return;

            String digitos = e.toString().replaceAll("\\D", "");
            if (digitos.length() > maxDigitos) digitos = digitos.substring(0, maxDigitos);

            String formatado = digitos.length() > posicaoSeparador
                    ? digitos.substring(0, posicaoSeparador) + separador
                            + digitos.substring(posicaoSeparador)
                    : digitos;

            if (!formatado.equals(e.toString())) {
                ajustando = true;
                e.replace(0, e.length(), formatado);
                ajustando = false;
            }
        }
    }
}
