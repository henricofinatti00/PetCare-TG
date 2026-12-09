package com.example.petcare.data;

import com.example.petcare.model.Animal;
import com.example.petcare.model.Avaliacao;
import com.example.petcare.model.Clinica;
import com.example.petcare.model.ItemOrcamento;
import com.example.petcare.model.SolicitacaoVinculo;
import com.example.petcare.model.Tutor;
import com.example.petcare.model.Veterinario;
import com.example.petcare.net.Api;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

// guarda os dados do app e fala com a API
public class DataManager {

    public enum TipoUsuario { TUTOR, VETERINARIO }

    // resposta das operações que esperam o servidor
    public interface Resultado {
        void ok();

        void erro(String mensagem);
    }

    private static DataManager instance;

    private final List<Tutor> tutores = new ArrayList<>();
    private final List<Veterinario> veterinarios = new ArrayList<>();
    private final List<Clinica> clinicas = new ArrayList<>();
    private final List<Animal> animais = new ArrayList<>();
    private final List<SolicitacaoVinculo> solicitacoes = new ArrayList<>();
    // avaliações por clínica
    private final Map<String, List<Avaliacao>> avaliacoes = new HashMap<>();
    // denúncias por clínica
    private final Map<String, List<String>> denuncias = new HashMap<>();
    // veterinários já conhecidos, por id
    private final Map<Long, Veterinario> vetsPorId = new HashMap<>();

    // usuário logado (tutor ou veterinário)
    private Object usuarioLogado;
    private TipoUsuario tipoUsuarioLogado;

    private DataManager() {
    }

    public static DataManager getInstance() {
        if (instance == null) {
            instance = new DataManager();
        }
        return instance;
    }

    // Sessão: login, cadastro, logout

    public void login(String cpf, String senha, final Resultado r) {
        Api.post("/auth/login", obj("cpf", cpf, "senha", senha), respostaDeLogin(r));
    }

    public void cadastrarTutor(String nome, String cpf, String email, String senha, Resultado r) {
        Api.post("/auth/cadastro/tutor",
                obj("nome", nome, "cpf", cpf, "email", email, "senha", senha), respostaDeLogin(r));
    }

    public void cadastrarVeterinario(String nome, String cpf, String crmv, String emailProfissional,
                                     String senha, Resultado r) {
        Api.post("/auth/cadastro/veterinario",
                obj("nome", nome, "cpf", cpf, "crmv", crmv, "email_profissional", emailProfissional,
                        "senha", senha), respostaDeLogin(r));
    }

    // sessão salva no aparelho
    private static final String PREFS_SESSAO = "petcare_sessao";
    private static final String CHAVE_TOKEN = "token";

    private static android.content.SharedPreferences prefsSessao() {
        return com.example.petcare.PetCareApp.get().getSharedPreferences(PREFS_SESSAO,
                android.content.Context.MODE_PRIVATE);
    }

    private static void salvarToken(String token) {
        if (com.example.petcare.PetCareApp.get() == null) return;
        prefsSessao().edit().putString(CHAVE_TOKEN, token).apply();
    }

    private static void apagarTokenSalvo() {
        if (com.example.petcare.PetCareApp.get() == null) return;
        prefsSessao().edit().remove(CHAVE_TOKEN).apply();
    }

    // true se há sessão salva
    public boolean temSessaoSalva() {
        return com.example.petcare.PetCareApp.get() != null && prefsSessao().getString(CHAVE_TOKEN, null) != null;
    }

    // restaura o login salvo
    public void restaurarSessao(final Resultado r) {
        final String token = com.example.petcare.PetCareApp.get() == null ? null
                : prefsSessao().getString(CHAVE_TOKEN, null);
        if (token == null) {
            r.erro("Sem sessão salva");
            return;
        }
        Api.setToken(token);
        Api.get("/me", new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                try {
                    JSONObject resp = new JSONObject();
                    resp.put("token", token);
                    resp.put("usuario", (JSONObject) json);
                    entrar(resp, r);
                } catch (Exception e) {
                    r.erro("Resposta inesperada do servidor");
                }
            }

            @Override
            public void falha(int status, String mensagem) {
                if (status == 401) { // sessão expirada: precisa entrar de novo
                    apagarTokenSalvo();
                    Api.setToken(null);
                }
                r.erro(mensagem);
            }
        });
    }

    private Api.Callback respostaDeLogin(final Resultado r) {
        return new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                try {
                    entrar((JSONObject) json, r);
                } catch (Exception e) {
                    r.erro("Resposta inesperada do servidor");
                }
            }

            @Override
            public void falha(int status, String mensagem) {
                r.erro(mensagem);
            }
        };
    }

    private void entrar(JSONObject resp, Resultado r) throws JSONException {
        limparCache();
        Api.setToken(resp.getString("token"));
        salvarToken(resp.getString("token"));
        JSONObject u = resp.getJSONObject("usuario");

        if ("TUTOR".equals(u.getString("tipo"))) {
            Tutor t = new Tutor(u.getString("nome"), u.getString("cpf"), u.getString("email"), "");
            t.setServerId(u.getLong("id"));
            t.setFotoUri(fotoOuNulo(u));
            tutores.add(t);
            logarTutor(t);
        } else {
            Veterinario v = new Veterinario(u.getString("nome"), u.getString("cpf"), u.getString("crmv"),
                    u.getString("email_profissional"), "");
            v.setServerId(u.getLong("id"));
            v.setFotoUri(fotoOuNulo(u));
            v.setIdade(u.optInt("idade", 0));
            v.setEspecialidade(texto(u, "especialidade"));
            v.setTrabalhaEmClinica(u.optBoolean("trabalha_em_clinica", false));
            vetsPorId.put(v.getServerId(), v);
            veterinarios.add(v);
            logarVeterinario(v);
        }
        sincronizar(r);
    }

    public void logarTutor(Tutor tutor) {
        this.usuarioLogado = tutor;
        this.tipoUsuarioLogado = TipoUsuario.TUTOR;
    }

    public void logarVeterinario(Veterinario veterinario) {
        this.usuarioLogado = veterinario;
        this.tipoUsuarioLogado = TipoUsuario.VETERINARIO;
    }

    public void logout() {
        if (Api.getToken() != null) {
            Api.post("/auth/logout", null, null);
        }
        Api.setToken(null);
        apagarTokenSalvo();
        com.example.petcare.util.FotoCache.limpar();
        limparCache();
    }

    private void limparCache() {
        usuarioLogado = null;
        tipoUsuarioLogado = null;
        tutores.clear();
        veterinarios.clear();
        clinicas.clear();
        animais.clear();
        solicitacoes.clear();
        avaliacoes.clear();
        denuncias.clear();
        vetsPorId.clear();
    }

    public Tutor getTutorLogado() {
        return tipoUsuarioLogado == TipoUsuario.TUTOR ? (Tutor) usuarioLogado : null;
    }

    public Veterinario getVeterinarioLogado() {
        return tipoUsuarioLogado == TipoUsuario.VETERINARIO ? (Veterinario) usuarioLogado : null;
    }

    public TipoUsuario getTipoUsuarioLogado() {
        return tipoUsuarioLogado;
    }

    public List<Tutor> getTutores() {
        return tutores;
    }

    public List<Veterinario> getVeterinarios() {
        return veterinarios;
    }

    // sincroniza com o servidor

    // recarrega os dados do servidor
    public void sincronizar(final Resultado r) {
        if (usuarioLogado == null) {
            if (r != null) r.erro("Nenhum usuário logado");
            return;
        }
        Api.get("/sync", new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                try {
                    aplicarSync((JSONObject) json);
                    if (r != null) r.ok();
                } catch (Exception e) {
                    if (r != null) r.erro("Erro ao ler os dados do servidor");
                }
            }

            @Override
            public void falha(int status, String mensagem) {
                if (r != null) r.erro(mensagem);
            }
        });
    }

    private void aplicarSync(JSONObject s) throws JSONException {
        // atualiza a lista de clínicas
        Map<Long, Clinica> existentes = new HashMap<>();
        for (Clinica c : clinicas) existentes.put(c.getServerId(), c);

        List<Clinica> novas = new ArrayList<>();
        JSONArray arrClinicas = s.getJSONArray("clinicas");
        for (int i = 0; i < arrClinicas.length(); i++) {
            JSONObject j = arrClinicas.getJSONObject(i);
            long id = j.getLong("id");
            JSONObject resp = j.getJSONObject("responsavel");
            Veterinario responsavel = veterinarioPorId(resp.getLong("id"), resp.getString("nome"));

            Clinica c = existentes.get(id);
            if (c == null) {
                c = new Clinica(j.getString("nome"), j.getString("endereco"), texto(j, "telefone"),
                        j.optDouble("latitude", 0), j.optDouble("longitude", 0), responsavel);
                c.setServerId(id);
            } else {
                c.setNome(j.getString("nome"));
                c.setEndereco(j.getString("endereco"));
                c.setTelefone(texto(j, "telefone"));
                c.setLatitude(j.optDouble("latitude", 0));
                c.setLongitude(j.optDouble("longitude", 0));
                c.setResponsavel(responsavel);
            }
            c.setCep(texto(j, "cep"));
            c.setNumero(texto(j, "numero"));

            JSONArray arrDias = j.getJSONArray("dias");
            boolean[] dias = new boolean[7];
            for (int d = 0; d < 7 && d < arrDias.length(); d++) dias[d] = arrDias.getBoolean(d);
            c.setHorario(j.optBoolean("aberto_24h", false), texto(j, "hora_abertura"),
                    texto(j, "hora_fechamento"), dias);

            // tabela de preços informada pela clínica
            List<ItemOrcamento> precos = new ArrayList<>();
            JSONArray arrPrecos = j.optJSONArray("precos");
            for (int p = 0; arrPrecos != null && p < arrPrecos.length(); p++) {
                JSONObject pj = arrPrecos.getJSONObject(p);
                try {
                    precos.add(new ItemOrcamento(ItemOrcamento.Categoria.valueOf(pj.getString("categoria")),
                            pj.getString("descricao"), pj.getDouble("valor"), ""));
                } catch (IllegalArgumentException ignorado) {
                    // ignora categoria desconhecida
                }
            }
            c.setPrecos(precos);
            novas.add(c);
        }
        clinicas.clear();
        clinicas.addAll(novas);

        // Pets do tutor logado
        if (tipoUsuarioLogado == TipoUsuario.TUTOR) {
            Tutor tutor = (Tutor) usuarioLogado;
            Map<Long, Animal> animaisExistentes = new HashMap<>();
            for (Animal a : animais) animaisExistentes.put(a.getServerId(), a);

            List<Animal> novosAnimais = new ArrayList<>();
            JSONArray arrAnimais = s.getJSONArray("animais");
            for (int i = 0; i < arrAnimais.length(); i++) {
                JSONObject j = arrAnimais.getJSONObject(i);
                long id = j.getLong("id");
                Animal a = animaisExistentes.get(id);
                if (a == null) {
                    a = new Animal("", "", "", 0, "", "", tutor);
                    a.setServerId(id);
                }
                a.setNome(j.getString("nome"));
                a.setEspecie(j.getString("especie"));
                a.setRaca(texto(j, "raca"));
                a.setIdade(j.optInt("idade", 0));
                a.setPorte(j.getString("porte"));
                a.setDescricao(texto(j, "descricao"));
                a.setFotoUri(fotoOuNulo(j));
                novosAnimais.add(a);
            }
            animais.clear();
            animais.addAll(novosAnimais);
        }

        // vínculos do veterinário e pedidos a aprovar
        solicitacoes.clear();
        if (tipoUsuarioLogado == TipoUsuario.VETERINARIO) {
            Veterinario vet = (Veterinario) usuarioLogado;
            vet.setClinicaVinculada(null);

            if (!s.isNull("vinculo")) {
                JSONObject v = s.getJSONObject("vinculo");
                Clinica clinica = clinicaPorServerId(v.getLong("clinica_id"));
                if (clinica != null) {
                    SolicitacaoVinculo sol = new SolicitacaoVinculo(vet, clinica);
                    sol.setServerId(v.getLong("id"));
                    SolicitacaoVinculo.Status status = SolicitacaoVinculo.Status.valueOf(v.getString("status"));
                    sol.setStatus(status);
                    solicitacoes.add(sol);
                    if (status == SolicitacaoVinculo.Status.APROVADA) vet.setClinicaVinculada(clinica);
                }
            }

            JSONArray pendentes = s.getJSONArray("pendentes");
            for (int i = 0; i < pendentes.length(); i++) {
                JSONObject p = pendentes.getJSONObject(i);
                JSONObject pv = p.getJSONObject("veterinario");
                Clinica clinica = clinicaPorServerId(p.getJSONObject("clinica").getLong("id"));
                if (clinica == null) continue;

                Veterinario solicitante = veterinarioPorId(pv.getLong("id"), pv.getString("nome"));
                solicitante.setCrmv(texto(pv, "crmv"));
                solicitante.setEspecialidade(texto(pv, "especialidade"));
                if (solicitante == vet) continue; // o próprio pedido já entrou acima

                SolicitacaoVinculo sol = new SolicitacaoVinculo(solicitante, clinica);
                sol.setServerId(p.getLong("id"));
                solicitacoes.add(sol);
            }
        }

        // Avaliações
        avaliacoes.clear();
        JSONArray arrAval = s.getJSONArray("avaliacoes");
        for (int i = 0; i < arrAval.length(); i++) {
            JSONObject j = arrAval.getJSONObject(i);
            String chave = j.getString("clinica_chave");
            boolean minha = tipoUsuarioLogado != null
                    && tipoUsuarioLogado.name().equals(j.getString("autor_tipo"))
                    && j.getLong("autor_id") == idDoUsuarioLogado();
            Object autor = minha ? usuarioLogado : new Object();

            List<Avaliacao> lista = avaliacoes.get(chave);
            if (lista == null) {
                lista = new ArrayList<>();
                avaliacoes.put(chave, lista);
            }
            int[] notas = new int[Avaliacao.QTD_CATEGORIAS];
            for (int c = 0; c < notas.length; c++) {
                int v = j.optInt(Avaliacao.CHAVES[c], 0);
                notas[c] = v > 0 ? v : j.optInt("nota", 0); // avaliação antiga usa a nota geral
            }
            lista.add(new Avaliacao(autor, j.getString("autor_nome"), notas, texto(j, "comentario")));
        }
    }

    private Veterinario veterinarioPorId(long id, String nome) {
        Veterinario v = vetsPorId.get(id);
        if (v == null) {
            v = new Veterinario(nome, "", "", "", "");
            v.setServerId(id);
            vetsPorId.put(id, v);
            veterinarios.add(v);
        } else if (v != usuarioLogado) {
            v.setNome(nome);
        }
        return v;
    }

    private Clinica clinicaPorServerId(long id) {
        for (Clinica c : clinicas) {
            if (c.getServerId() == id) return c;
        }
        return null;
    }

    private long idDoUsuarioLogado() {
        if (tipoUsuarioLogado == TipoUsuario.TUTOR) return ((Tutor) usuarioLogado).getServerId();
        if (tipoUsuarioLogado == TipoUsuario.VETERINARIO) return ((Veterinario) usuarioLogado).getServerId();
        return 0;
    }

    // foto de perfil

    // salva a foto do usuário logado
    public void salvarFoto(String fotoBase64) {
        if (usuarioLogado == null) return;
        enviar("PUT", "/me", obj("foto_uri", fotoBase64 == null ? "" : fotoBase64));
    }

    private static String fotoOuNulo(JSONObject u) {
        String foto = texto(u, "foto_uri");
        return foto.isEmpty() ? null : foto;
    }

    // Perfil do veterinário

    // salva o perfil do veterinário
    public void salvarPerfilVeterinario(Veterinario vet) {
        if (vet == null || vet != usuarioLogado) return;
        enviar("PUT", "/me", obj("nome", vet.getNome(), "idade", vet.getIdade(),
                "especialidade", vet.getEspecialidade() == null ? "" : vet.getEspecialidade(),
                "trabalha_em_clinica", vet.isTrabalhaEmClinica()));
    }

    // Clínicas

    public List<Clinica> getClinicas() {
        return clinicas;
    }

    public List<Clinica> getClinicasDoVeterinario(Veterinario veterinario) {
        List<Clinica> lista = new ArrayList<>();
        for (Clinica c : clinicas) {
            if (c.getResponsavel() == veterinario) {
                lista.add(c);
            }
        }
        return lista;
    }

    // cadastra a clínica e depois põe na lista
    public void criarClinica(final Clinica clinica, final Resultado r) {
        Api.post("/clinicas", corpoDaClinica(clinica), new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                try {
                    clinica.setServerId(((JSONObject) json).getLong("id"));
                    clinicas.add(clinica);
                    r.ok();
                } catch (Exception e) {
                    r.erro("Resposta inesperada do servidor");
                }
            }

            @Override
            public void falha(int status, String mensagem) {
                r.erro(mensagem);
            }
        });
    }

    // salva as alterações da clínica
    public void atualizarClinica(Clinica clinica) {
        if (clinica.getServerId() <= 0) return;
        enviar("PUT", "/clinicas/" + clinica.getServerId(), corpoDaClinica(clinica));
    }

    private JSONObject corpoDaClinica(Clinica c) {
        JSONArray dias = new JSONArray();
        boolean[] d = c.getDiasAbertos();
        for (boolean aberto : d) dias.put(aberto);
        JSONArray precos = new JSONArray();
        for (ItemOrcamento p : c.getPrecos()) {
            precos.put(obj("categoria", p.getCategoria().name(), "descricao", p.getDescricao(),
                    "valor", p.getValor()));
        }
        return obj("nome", c.getNome(), "endereco", c.getEndereco(), "numero", c.getNumero(), "cep", c.getCep(),
                "telefone", c.getTelefone() == null ? "" : c.getTelefone(),
                "latitude", c.getLatitude(), "longitude", c.getLongitude(),
                "aberto_24h", c.isAberto24h(),
                "hora_abertura", c.getHoraAbertura(), "hora_fechamento", c.getHoraFechamento(),
                "dias", dias, "precos", precos);
    }

    // exclui a clínica e seus vínculos
    public boolean removerClinica(Clinica clinica) {
        if (!clinicas.remove(clinica)) return false;

        Iterator<SolicitacaoVinculo> it = solicitacoes.iterator();
        while (it.hasNext()) {
            if (it.next().getClinica() == clinica) {
                it.remove();
            }
        }
        for (Veterinario v : veterinarios) {
            if (v.getClinicaVinculada() == clinica) {
                v.setClinicaVinculada(null);
            }
        }
        if (clinica.getServerId() > 0) {
            enviar("DELETE", "/clinicas/" + clinica.getServerId(), null);
        }
        return true;
    }

    public Clinica getClinicaPorChave(String chave) {
        for (Clinica c : clinicas) {
            if (c.getChave().equals(chave)) {
                return c;
            }
        }
        return null; // clínica do mapa não está na lista
    }

    // Vínculo veterinário clínica

    // cria um pedido de vínculo
    public void solicitarVinculo(Veterinario vet, Clinica clinica) {
        removerSolicitacaoDe(vet);
        vet.setClinicaVinculada(null);
        final SolicitacaoVinculo sol = new SolicitacaoVinculo(vet, clinica);
        solicitacoes.add(sol);

        if (clinica.getServerId() > 0) {
            Api.post("/vinculos", obj("clinica_id", clinica.getServerId()), new Api.Callback() {
                @Override
                public void sucesso(Object json) {
                    try {
                        sol.setServerId(((JSONObject) json).getLong("id"));
                    } catch (Exception ignorado) {
                    }
                }

                @Override
                public void falha(int status, String mensagem) {
                    falhouGravacao(mensagem);
                }
            });
        }
    }

    // pedido atual do veterinário (ou null)
    public SolicitacaoVinculo getSolicitacaoDoVeterinario(Veterinario vet) {
        for (SolicitacaoVinculo s : solicitacoes) {
            if (s.getVeterinario() == vet) {
                return s;
            }
        }
        return null;
    }

    // pedidos pendentes para aprovar
    public List<SolicitacaoVinculo> getSolicitacoesParaResponsavel(Veterinario responsavel) {
        List<SolicitacaoVinculo> lista = new ArrayList<>();
        for (SolicitacaoVinculo s : solicitacoes) {
            if (s.getStatus() == SolicitacaoVinculo.Status.PENDENTE
                    && s.getClinica().getResponsavel() == responsavel) {
                lista.add(s);
            }
        }
        return lista;
    }

    public void aprovarVinculo(SolicitacaoVinculo s) {
        s.setStatus(SolicitacaoVinculo.Status.APROVADA);
        s.getVeterinario().setClinicaVinculada(s.getClinica());
        if (s.getServerId() > 0) {
            enviar("POST", "/vinculos/" + s.getServerId() + "/aprovar", null);
        }
    }

    public void recusarVinculo(SolicitacaoVinculo s) {
        s.setStatus(SolicitacaoVinculo.Status.RECUSADA);
        s.getVeterinario().setClinicaVinculada(null);
        if (s.getServerId() > 0) {
            enviar("POST", "/vinculos/" + s.getServerId() + "/recusar", null);
        }
    }

    // cancela o pedido ou desfaz o vínculo
    public void removerVinculo(Veterinario vet) {
        removerSolicitacaoDe(vet);
        vet.setClinicaVinculada(null);
        if (vet == usuarioLogado) {
            enviar("DELETE", "/vinculos/meu", null);
        }
    }

    private void removerSolicitacaoDe(Veterinario vet) {
        Iterator<SolicitacaoVinculo> it = solicitacoes.iterator();
        while (it.hasNext()) {
            if (it.next().getVeterinario() == vet) {
                it.remove();
            }
        }
    }

    // Avaliações de clínicas

    public List<Avaliacao> getAvaliacoes(String chave) {
        List<Avaliacao> lista = avaliacoes.get(chave);
        return lista == null ? new ArrayList<Avaliacao>() : lista;
    }

    // nota geral: média das 6 categorias
    public double getMediaNota(String chave) {
        List<Avaliacao> lista = getAvaliacoes(chave);
        if (lista.isEmpty()) return 0;
        double soma = 0;
        for (Avaliacao a : lista) soma += a.getMedia();
        return soma / lista.size();
    }

    // média de uma categoria
    public double getMediaCategoria(String chave, int categoria) {
        int soma = 0, n = 0;
        for (Avaliacao a : getAvaliacoes(chave)) {
            int v = a.getNota(categoria);
            if (v > 0) {
                soma += v;
                n++;
            }
        }
        return n == 0 ? 0 : (double) soma / n;
    }

    // avaliação do usuário logado nesta clínica
    public Avaliacao getAvaliacaoDoUsuario(String chave) {
        for (Avaliacao a : getAvaliacoes(chave)) {
            if (a.getAutor() == usuarioLogado) {
                return a;
            }
        }
        return null;
    }

    // cria ou atualiza a avaliação do usuário
    public void avaliarClinica(String chave, int[] notas, String comentario) {
        if (usuarioLogado == null) return;

        List<Avaliacao> lista = avaliacoes.get(chave);
        if (lista == null) {
            lista = new ArrayList<>();
            avaliacoes.put(chave, lista);
        }

        Avaliacao existente = getAvaliacaoDoUsuario(chave);
        if (existente != null) {
            lista.remove(existente);
        }
        lista.add(new Avaliacao(usuarioLogado, getNomeUsuarioLogado(), notas, comentario));

        JSONObject corpo = obj("comentario", comentario == null ? "" : comentario);
        try {
            for (int c = 0; c < notas.length; c++) corpo.put(Avaliacao.CHAVES[c], notas[c]);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        enviar("PUT", "/clinicas/" + chave + "/avaliacoes", corpo);
    }

    public void denunciarClinica(String chave, String motivo) {
        List<String> lista = denuncias.get(chave);
        if (lista == null) {
            lista = new ArrayList<>();
            denuncias.put(chave, lista);
        }
        lista.add(motivo);

        if (usuarioLogado != null) {
            enviar("POST", "/clinicas/" + chave + "/denuncias", obj("motivo", motivo));
        }
    }

    private String getNomeUsuarioLogado() {
        if (tipoUsuarioLogado == TipoUsuario.TUTOR) {
            return ((Tutor) usuarioLogado).getNome();
        } else if (tipoUsuarioLogado == TipoUsuario.VETERINARIO) {
            return "Dr(a). " + ((Veterinario) usuarioLogado).getNome();
        }
        return "Anônimo";
    }

    // Animais

    // cadastra o pet e depois põe na lista
    public void criarAnimal(final Animal animal, final Resultado r) {
        Api.post("/animais", corpoDoAnimal(animal), new Api.Callback() {
            @Override
            public void sucesso(Object json) {
                try {
                    animal.setServerId(((JSONObject) json).getLong("id"));
                    animais.add(animal);
                    r.ok();
                } catch (Exception e) {
                    r.erro("Resposta inesperada do servidor");
                }
            }

            @Override
            public void falha(int status, String mensagem) {
                r.erro(mensagem);
            }
        });
    }

    // salva as alterações do pet
    public void atualizarAnimal(Animal animal) {
        if (animal.getServerId() <= 0) return;
        enviar("PUT", "/animais/" + animal.getServerId(), corpoDoAnimal(animal));
    }

    private JSONObject corpoDoAnimal(Animal a) {
        return obj("nome", a.getNome(), "especie", a.getEspecie(),
                "raca", a.getRaca() == null ? "" : a.getRaca(), "idade", a.getIdade(),
                "porte", a.getPorte(), "descricao", a.getDescricao() == null ? "" : a.getDescricao(),
                "foto_uri", a.getFotoUri() == null ? "" : a.getFotoUri());
    }

    // exclui o pet da lista
    public boolean removerAnimal(Animal animal) {
        boolean removeu = animais.remove(animal);
        if (removeu && animal.getServerId() > 0) {
            enviar("DELETE", "/animais/" + animal.getServerId(), null);
        }
        return removeu;
    }

    public List<Animal> getAnimais() {
        return animais;
    }

    public List<Animal> getAnimaisDoTutor(Tutor tutor) {
        List<Animal> lista = new ArrayList<>();
        for (Animal a : animais) {
            if (a.getTutor() == tutor) {
                lista.add(a);
            }
        }
        return lista;
    }

    // Utilitários

    // grava sem esperar; se falhar, recarrega
    private void enviar(String metodo, String caminho, JSONObject corpo) {
        Api.requisicao(metodo, caminho, corpo, new Api.Callback() {
            @Override
            public void sucesso(Object json) {
            }

            @Override
            public void falha(int status, String mensagem) {
                falhouGravacao(mensagem);
            }
        });
    }

    private void falhouGravacao(String mensagem) {
        Api.avisar("Não foi possível salvar: " + mensagem);
        sincronizar(null);
    }

    // monta um JSON de pares chave/valor
    private static JSONObject obj(Object... pares) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < pares.length; i += 2) {
                o.put((String) pares[i], pares[i + 1]);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }

    // texto do JSON sem o null
    private static String texto(JSONObject o, String chave) {
        return o.isNull(chave) ? "" : o.optString(chave, "");
    }
}
