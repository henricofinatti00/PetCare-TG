package com.example.petcare.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import android.content.Context;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.data.DataManager;
import com.example.petcare.model.Clinica;
import com.example.petcare.util.HorarioUtils;
import com.google.gson.JsonObject;

import org.json.JSONArray;
import org.json.JSONObject;
import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.location.LocationComponent;
import org.maplibre.android.location.LocationComponentActivationOptions;
import org.maplibre.android.location.modes.CameraMode;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.plugins.annotation.Symbol;
import org.maplibre.android.plugins.annotation.SymbolManager;
import org.maplibre.android.plugins.annotation.SymbolOptions;
import org.maplibre.android.style.layers.Property;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;

// aba Mapa: localização, clínicas do app e do OpenStreetMap
public class MapaFragment extends Fragment {

    private static final LatLng LOCALIZACAO_PADRAO = new LatLng(-21.2089, -50.4328); // Araçatuba/SP

    // estilo do OpenFreeMap (grátis, sem chave)
    private static final String ESTILO_MAPA = "https://tiles.openfreemap.org/styles/liberty";

    // se o servidor falhar, tenta o próximo
    private static final String[] OVERPASS_URLS = {
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
            "https://overpass.openstreetmap.fr/api/interpreter"
    };
    private static final String TAG = "PetCare";
    private static final double ZOOM_MINIMO_BUSCA = 11.0; // evita buscar uma área enorme
    private static final long INTERVALO_BUSCA_MS = 700;   // aumente p/ 1000-1500 se der erro 429

    // cache em disco: pins aparecem na hora
    private static final String PREFS_OSM = "petcare_osm_cache";
    private static final String CHAVE_PREFS_OSM = "clinicas";
    private static final int MAX_CLINICAS_NO_DISCO = 2000;
    private static boolean cacheDiscoCarregado = false;

    private static class ClinicaOsm {
        String id, nome, endereco, horario;
        double lat, lon;
        String telefone = "";
    }

    // clínicas do OSM já baixadas (vale para o app todo)
    private static final Map<String, ClinicaOsm> cacheOsm = new LinkedHashMap<>();

    // Cores: o vermelho vale para "fechada" nos dois tipos
    private static final String COR_ABERTO_APP = "#1E88E5";   // cadastrada no app + aberta (azul)
    private static final String COR_ABERTO_OSM = "#43A047";   // do Google/OSM + aberta (verde)
    private static final String COR_FECHADO = "#E53935";      // fechada (vermelho)
    private static final String COR_SEM_HORARIO = "#9E9E9E";  // sem horário / não entendi (cinza)
    private static final long INTERVALO_CORES_MS = 30_000;    // reavalia aberto/fechado a cada 30 s

    // nomes das imagens de pin (uma por cor)
    private static final String PIN_ABERTO_APP = "pin-aberto-app";
    private static final String PIN_ABERTO_OSM = "pin-aberto-osm";
    private static final String PIN_FECHADO = "pin-fechado";
    private static final String PIN_SEM_HORARIO = "pin-sem-horario";
    private static final float LARGURA_PIN_DP = 34f; // altura sai proporcional (24x30)

    private static class Marcador {
        Symbol symbol;
        HorarioUtils.Agenda agenda; // null = horário desconhecido
        boolean doApp;
        String pin;
    }

    private final List<Marcador> marcadores = new ArrayList<>();

    private final Runnable atualizadorCores = new Runnable() {
        @Override
        public void run() {
            atualizarCores();
            handlerUi.postDelayed(this, INTERVALO_CORES_MS);
        }
    };

    private MapView mapView;
    private TextView txtAviso;
    private MapLibreMap mapLibreMap;
    private Style estilo;
    private SymbolManager symbolManager;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    // um fio por servidor Overpass; vale a 1ª resposta
    private final ExecutorService redePool = Executors.newFixedThreadPool(OVERPASS_URLS.length);
    private final Handler handlerUi = new Handler(Looper.getMainLooper());
    private final Set<String> idsJaMarcados = new HashSet<>();

    private boolean buscando = false;
    private boolean buscaPendente = false;
    private boolean buscaAgendada = false;
    private int falhasSeguidas = 0;
    private volatile String motivoFalha = "";
    private boolean avisoDeErro = false;
    private LatLngBounds areaJaBuscada = null;

    private final ActivityResultLauncher<String> pedirPermissaoLocalizacao =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedida -> {
                if (mapLibreMap == null || estilo == null || txtAviso == null) return;

                if (concedida) {
                    ativarLocalizacaoAtual();
                } else {
                    txtAviso.setText("Sem permissão de localização — mostrando região padrão");
                    mapLibreMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LOCALIZACAO_PADRAO, 13.0));
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        MapLibre.getInstance(requireContext()); // obrigatório antes de inflar o MapView
        return inflater.inflate(R.layout.fragment_mapa, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mapView = view.findViewById(R.id.mapView);
        txtAviso = view.findViewById(R.id.txtAvisoLocalizacao);

        mapView.onCreate(savedInstanceState);

        mapView.getMapAsync(map -> {
            mapLibreMap = map;
            mapLibreMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LOCALIZACAO_PADRAO, 13.0));

            mapLibreMap.setStyle(new Style.Builder().fromUri(ESTILO_MAPA), style -> {
                estilo = style;
                configurarMarcadores();
                adicionarClinicasDoApp();
                carregarCacheDoDisco();
                desenharCacheOsm();
                handlerUi.postDelayed(atualizadorCores, INTERVALO_CORES_MS);
                solicitarLocalizacaoAtual();

                // busca ao arrastar e ao parar o mapa
                mapLibreMap.addOnCameraMoveListener(() -> {
                    if (buscaAgendada) return;
                    buscaAgendada = true;
                    handlerUi.postDelayed(() -> {
                        buscaAgendada = false;
                        buscarClinicasNaRegiao();
                    }, INTERVALO_BUSCA_MS);
                });
                mapLibreMap.addOnCameraIdleListener(this::buscarClinicasNaRegiao);
                buscarClinicasNaRegiao();
            });
        });
    }

    // Localização

    private void solicitarLocalizacaoAtual() {
        boolean jaTemPermissao = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (jaTemPermissao) {
            ativarLocalizacaoAtual();
        } else {
            pedirPermissaoLocalizacao.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    @SuppressWarnings("MissingPermission")
    private void ativarLocalizacaoAtual() {
        LocationComponent location = mapLibreMap.getLocationComponent();
        location.activateLocationComponent(
                LocationComponentActivationOptions.builder(requireContext(), estilo)
                        .useDefaultLocationEngine(true)
                        .build());
        location.setLocationComponentEnabled(true);
        location.setCameraMode(CameraMode.TRACKING); // centraliza no usuário
        location.zoomWhileTracking(15.0);

        // sem localização em alguns segundos: some o aviso
        txtAviso.postDelayed(() -> {
            if (txtAviso != null) txtAviso.setVisibility(View.GONE);
        }, 6000);
    }

    // Marcadores

    private void configurarMarcadores() {
        registrarPin(PIN_ABERTO_APP, COR_ABERTO_APP);
        registrarPin(PIN_ABERTO_OSM, COR_ABERTO_OSM);
        registrarPin(PIN_FECHADO, COR_FECHADO);
        registrarPin(PIN_SEM_HORARIO, COR_SEM_HORARIO);

        symbolManager = new SymbolManager(mapView, mapLibreMap, estilo);
        symbolManager.setIconAllowOverlap(true);     // pins próximos não somem uns com os outros
        symbolManager.setIconIgnorePlacement(true);

        // ao tocar no pin, abre o painel da clínica
        symbolManager.addClickListener(symbol -> {
            if (!isAdded() || getChildFragmentManager().isStateSaved()
                    || getChildFragmentManager().findFragmentByTag("clinica") != null) {
                return true;
            }
            JsonObject d = symbol.getData().getAsJsonObject();
            String chave = d.get("chave").getAsString();
            String telefone = "";
            Clinica doApp = DataManager.getInstance().getClinicaPorChave(chave);
            if (doApp != null) {
                telefone = doApp.getTelefone() == null ? "" : doApp.getTelefone();
            } else if (chave.startsWith("osm:") && cacheOsm.get(chave.substring(4)) != null) {
                telefone = cacheOsm.get(chave.substring(4)).telefone;
            }
            ClinicaBottomSheet.novo(
                            chave,
                            d.get("nome").getAsString(),
                            d.get("endereco").getAsString(),
                            d.get("horario").getAsString(),
                            telefone)
                    .show(getChildFragmentManager(), "clinica");
            return true;
        });
    }

    private void criarMarcador(double lat, double lon, String nome, String endereco,
                               String horario, String chave, boolean doApp) {
        try {
            JsonObject dados = new JsonObject();
            dados.addProperty("nome", nome);
            dados.addProperty("endereco", endereco);
            dados.addProperty("horario", horario == null ? "" : horario);
            dados.addProperty("chave", chave);

            Marcador m = new Marcador();
            m.doApp = doApp;
            m.agenda = HorarioUtils.analisar(horario); // horário de Brasília
            m.pin = pinDoMarcador(m);

            m.symbol = symbolManager.create(new SymbolOptions()
                    .withLatLng(new LatLng(lat, lon))
                    .withIconImage(m.pin)
                    .withIconAnchor(Property.ICON_ANCHOR_BOTTOM) // a ponta do pin fica na coordenada
                    .withData(dados));
            marcadores.add(m);
        } catch (Exception e) {
            Log.w(TAG, "Não foi possível criar o marcador de " + nome + ": " + e);
        }
    }

    private String pinDoMarcador(Marcador m) {
        if (m.agenda == null) return PIN_SEM_HORARIO;
        if (!m.agenda.estaAberto()) return PIN_FECHADO;
        return m.doApp ? PIN_ABERTO_APP : PIN_ABERTO_OSM;
    }

    // monta o pin e registra no estilo do mapa
    private void registrarPin(String nome, String corHex) {
        float densidade = getResources().getDisplayMetrics().density;
        int largura = Math.round(LARGURA_PIN_DP * densidade);
        int altura = Math.round(LARGURA_PIN_DP * densidade * 30f / 24f);

        Drawable corpo = ContextCompat.getDrawable(requireContext(), R.drawable.ic_pin_base).mutate();
        corpo.setTint(Color.parseColor(corHex));
        Drawable pata = ContextCompat.getDrawable(requireContext(), R.drawable.ic_pin_paw).mutate();

        Bitmap bitmap = Bitmap.createBitmap(largura, altura, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        corpo.setBounds(0, 0, largura, altura);
        corpo.draw(canvas);
        pata.setBounds(0, 0, largura, altura);
        pata.draw(canvas);

        estilo.addImage(nome, bitmap);
    }

    // troca a cor dos pins que abriram ou fecharam
    private void atualizarCores() {
        if (symbolManager == null) return;
        for (Marcador m : marcadores) {
            String novo = pinDoMarcador(m);
            if (!novo.equals(m.pin)) {
                m.pin = novo;
                m.symbol.setIconImage(novo);
                symbolManager.update(m.symbol);
            }
        }
    }

    // clínicas do app (azul = aberta, vermelho = fechada)
    private void adicionarClinicasDoApp() {
        Log.d(TAG, "Clínicas do app no mapa: " + DataManager.getInstance().getClinicas().size());
        for (Clinica clinica : DataManager.getInstance().getClinicas()) {
            criarMarcador(clinica.getLatitude(), clinica.getLongitude(),
                    clinica.getNome(), clinica.getEnderecoCompleto(),
                    clinica.getHorarioFuncionamento(), clinica.getChave(), true);
        }
    }

    // Busca no OpenStreetMap

    // redesenha as clínicas do OSM já baixadas
    private void desenharCacheOsm() {
        for (ClinicaOsm c : cacheOsm.values()) {
            if (idsJaMarcados.add(c.id)) {
                criarMarcador(c.lat, c.lon, c.nome, c.endereco, c.horario, "osm:" + c.id, false);
            }
        }
    }

    private void buscarClinicasNaRegiao() {
        if (mapLibreMap == null || symbolManager == null) return;
        if (mapLibreMap.getCameraPosition().zoom < ZOOM_MINIMO_BUSCA) return;

        // busca em andamento: repete quando terminar
        if (buscando) {
            buscaPendente = true;
            return;
        }

        LatLngBounds visivel = mapLibreMap.getProjection().getVisibleRegion().latLngBounds;

        // tela dentro da área já buscada: não busca de novo
        if (areaJaBuscada != null && areaJaBuscada.contains(visivel)) return;

        // busca a tela + 25% de margem
        double margemLat = (visivel.getLatNorth() - visivel.getLatSouth()) * 0.25;
        double margemLon = (visivel.getLonEast() - visivel.getLonWest()) * 0.25;
        final LatLngBounds areaBusca = LatLngBounds.from(
                visivel.getLatNorth() + margemLat, visivel.getLonEast() + margemLon,
                visivel.getLatSouth() - margemLat, visivel.getLonWest() - margemLon);

        final String bbox = String.format(Locale.US, "%f,%f,%f,%f",
                areaBusca.getLatSouth(), areaBusca.getLonWest(),
                areaBusca.getLatNorth(), areaBusca.getLonEast());

        buscando = true;
        if (txtAviso != null && idsJaMarcados.isEmpty()) {
            txtAviso.setText("Buscando clínicas…");
            txtAviso.setVisibility(View.VISIBLE);
            avisoDeErro = true; // some quando a busca der certo
        }
        executor.execute(() -> {
            List<ClinicaOsm> encontradas = new ArrayList<>();
            boolean sucesso = false;
            try {
                encontradas = baixarClinicas(bbox);
                sucesso = true;
            } catch (Exception e) {
                motivoFalha = String.valueOf(e.getMessage());
                Log.w(TAG, "Busca de clínicas no OSM falhou: " + motivoFalha);
            }

            final List<ClinicaOsm> resultado = encontradas;
            final boolean ok = sucesso;
            handlerUi.post(() -> {
                buscando = false;
                if (symbolManager == null) return; // fragment já foi destruído

                if (ok) {
                    areaJaBuscada = areaBusca; // só marca como buscada se deu certo
                    falhasSeguidas = 0;
                    Log.d(TAG, "OSM: " + resultado.size() + " clínicas nesta região");
                    if (txtAviso != null) {
                        if (resultado.isEmpty() && idsJaMarcados.isEmpty()) {
                            txtAviso.setText("Nenhuma clínica veterinária encontrada nesta área do mapa");
                            txtAviso.setVisibility(View.VISIBLE);
                            avisoDeErro = true;
                        } else if (avisoDeErro) {
                            txtAviso.setVisibility(View.GONE);
                            avisoDeErro = false;
                        }
                    }
                } else if (falhasSeguidas < 4) {
                    // falhou: tenta de novo sozinho
                    falhasSeguidas++;
                    if (txtAviso != null && idsJaMarcados.isEmpty()) {
                        txtAviso.setText("Falha ao buscar clínicas (" + motivoFalha + "). Tentando de novo…");
                        txtAviso.setVisibility(View.VISIBLE);
                        avisoDeErro = true;
                    }
                    handlerUi.postDelayed(this::buscarClinicasNaRegiao, 1500L * falhasSeguidas);
                } else if (txtAviso != null) {
                    // esgotou as tentativas: avisa na tela
                    txtAviso.setText("Não consegui carregar as clínicas da região (" + motivoFalha
                            + "). Arraste o mapa para tentar de novo.");
                    txtAviso.setVisibility(View.VISIBLE);
                    avisoDeErro = true;
                }

                for (ClinicaOsm c : resultado) {
                    cacheOsm.put(c.id, c);
                    if (idsJaMarcados.add(c.id)) { // ignora as que já estão no mapa
                        criarMarcador(c.lat, c.lon, c.nome, c.endereco,
                                c.horario, "osm:" + c.id, false);
                    }
                }

                if (ok && !resultado.isEmpty()) salvarCacheNoDisco();

                // se continuou arrastando, busca a nova área
                if (buscaPendente) {
                    buscaPendente = false;
                    buscarClinicasNaRegiao();
                }
            });
        });
    }

    // consulta os 3 servidores e usa o 1º com clínicas
    private List<ClinicaOsm> baixarClinicas(String bbox) throws Exception {
        ExecutorCompletionService<List<ClinicaOsm>> servico = new ExecutorCompletionService<>(redePool);
        for (String url : OVERPASS_URLS) {
            servico.submit(() -> baixarClinicasDe(url, bbox));
        }

        Exception ultimoErro = null;
        List<ClinicaOsm> vazia = null;
        for (int i = 0; i < OVERPASS_URLS.length; i++) {
            try {
                Future<List<ClinicaOsm>> pronto = servico.poll(40, TimeUnit.SECONDS);
                if (pronto == null) throw new Exception("tempo esgotado (internet lenta ou bloqueada)");
                List<ClinicaOsm> r = pronto.get();
                if (!r.isEmpty()) return r;
                vazia = r;
            } catch (ExecutionException e) {
                ultimoErro = e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
                Log.w(TAG, "Overpass falhou: " + ultimoErro.getMessage());
            } catch (java.util.concurrent.CancellationException | InterruptedException e) {
                throw e;
            } catch (Exception e) {
                ultimoErro = e;
                break;
            }
        }
        if (vazia != null) return vazia;
        throw ultimoErro != null ? ultimoErro : new Exception("Nenhum servidor respondeu");
    }

    private List<ClinicaOsm> baixarClinicasDe(String url, String bbox) throws Exception {
        String query = "[out:json][timeout:25];("
                + "nwr[\"amenity\"=\"veterinary\"](" + bbox + ");"
                + "nwr[\"healthcare\"=\"veterinary\"](" + bbox + ");"
                + ");out center tags qt;";

        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setRequestMethod("POST");
        con.setRequestProperty("User-Agent", "PetCare/1.0 (projeto academico TCC)");
        con.setConnectTimeout(8000);
        con.setReadTimeout(30000);
        con.setDoOutput(true);

        try (OutputStream os = con.getOutputStream()) {
            os.write(("data=" + URLEncoder.encode(query, "UTF-8")).getBytes("UTF-8"));
        }

        if (con.getResponseCode() != 200) {
            int codigo = con.getResponseCode();
            con.disconnect();
            throw new Exception("Overpass retornou HTTP " + codigo); // conta como falha e tenta de novo depois
        }

        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"))) {
            String linha;
            while ((linha = br.readLine()) != null) sb.append(linha);
        } finally {
            con.disconnect();
        }

        List<ClinicaOsm> lista = new ArrayList<>();
        JSONObject raiz = new JSONObject(sb.toString());
        // o Overpass responde 200 mesmo estourando o tempo
        String remark = raiz.optString("remark", "");
        if (remark.contains("runtime error")) {
            throw new Exception("Overpass incompleto: " + remark);
        }
        JSONArray elementos = raiz.getJSONArray("elements");

        for (int i = 0; i < elementos.length(); i++) {
            JSONObject el = elementos.getJSONObject(i);

            ClinicaOsm c = new ClinicaOsm();
            c.id = el.getString("type") + el.getLong("id");

            if (el.has("center")) { // "way" (prédio): usa o centro
                c.lat = el.getJSONObject("center").getDouble("lat");
                c.lon = el.getJSONObject("center").getDouble("lon");
            } else {
                c.lat = el.getDouble("lat");
                c.lon = el.getDouble("lon");
            }

            JSONObject tags = el.optJSONObject("tags");
            c.nome = tags != null ? tags.optString("name", "Clínica veterinária") : "Clínica veterinária";
            c.endereco = montarEndereco(tags);
            c.horario = tags != null ? HorarioUtils.traduzir(tags.optString("opening_hours", "")) : "";
            if (tags != null) {
                String tel = tags.optString("phone", "");
                if (tel.isEmpty()) tel = tags.optString("contact:phone", "");
                c.telefone = tel;
            }
            lista.add(c);
        }
        return lista;
    }

    // Cache em disco

    private void carregarCacheDoDisco() {
        if (cacheDiscoCarregado) return;
        cacheDiscoCarregado = true;
        try {
            String json = requireContext().getSharedPreferences(PREFS_OSM, Context.MODE_PRIVATE)
                    .getString(CHAVE_PREFS_OSM, null);
            if (json == null) return;

            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                ClinicaOsm c = new ClinicaOsm();
                c.id = o.getString("id");
                c.nome = o.getString("nome");
                c.endereco = o.optString("endereco", "");
                c.horario = o.optString("horario", "");
                c.telefone = o.optString("telefone", "");
                c.lat = o.getDouble("lat");
                c.lon = o.getDouble("lon");
                cacheOsm.put(c.id, c);
            }
            Log.d(TAG, "Cache em disco: " + cacheOsm.size() + " clínicas");
        } catch (Exception e) {
            Log.w(TAG, "Não consegui ler o cache em disco: " + e);
        }
    }

    private void salvarCacheNoDisco() {
        try {
            JSONArray arr = new JSONArray();
            for (ClinicaOsm c : cacheOsm.values()) {
                if (arr.length() >= MAX_CLINICAS_NO_DISCO) break;
                JSONObject o = new JSONObject();
                o.put("id", c.id);
                o.put("nome", c.nome);
                o.put("endereco", c.endereco);
                o.put("horario", c.horario);
                o.put("telefone", c.telefone);
                o.put("lat", c.lat);
                o.put("lon", c.lon);
                arr.put(o);
            }
            requireContext().getSharedPreferences(PREFS_OSM, Context.MODE_PRIVATE)
                    .edit().putString(CHAVE_PREFS_OSM, arr.toString()).apply();
        } catch (Exception e) {
            Log.w(TAG, "Não consegui salvar o cache em disco: " + e);
        }
    }

    private String montarEndereco(JSONObject tags) {
        if (tags == null) return "Endereço não informado";

        String rua = tags.optString("addr:street", "");
        String numero = tags.optString("addr:housenumber", "");
        String bairro = tags.optString("addr:suburb", "");

        StringBuilder sb = new StringBuilder(rua);
        if (!numero.isEmpty()) sb.append(sb.length() > 0 ? ", " : "").append(numero);
        if (!bairro.isEmpty()) sb.append(sb.length() > 0 ? " - " : "").append(bairro);

        return sb.length() > 0 ? sb.toString() : "Endereço não informado";
    }



    @Override
    public void onStart() {
        super.onStart();
        if (mapView != null) mapView.onStart();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }

    @Override
    public void onStop() {
        super.onStop();
        if (mapView != null) mapView.onStop();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) mapView.onSaveInstanceState(outState);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        handlerUi.removeCallbacksAndMessages(null);
        if (symbolManager != null) {
            symbolManager.onDestroy();
            symbolManager = null;
        }
        if (mapView != null) {
            mapView.onDestroy();
            mapView = null;
        }
        idsJaMarcados.clear();
        marcadores.clear();
        areaJaBuscada = null;
        buscando = false;
        buscaPendente = false;
        buscaAgendada = false;
        falhasSeguidas = 0;
        avisoDeErro = false;
        mapLibreMap = null;
        estilo = null;
        txtAviso = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
        redePool.shutdownNow();
    }
}