package com.example.petcare.model;

import com.example.petcare.util.HorarioUtils;

import java.util.ArrayList;
import java.util.List;

public class Clinica {

    private long serverId; // id no banco (0 = ainda não salvo)

    private final String id = java.util.UUID.randomUUID().toString();

    private String nome;
    private String endereco;
    private String numero = ""; // número do estabelecimento (ex.: 1200 ou S/N)
    private String telefone;
    private double latitude;
    private double longitude;
    private Veterinario responsavel;
    // texto do horário mostrado no mapa
    private String horarioFuncionamento = "";

    // horário estruturado (abre, fecha e dias)
    private String horaAbertura = "";
    private String horaFechamento = "";
    private boolean[] diasAbertos = new boolean[7];
    private boolean aberto24h = false;

    // CEP só com dígitos
    private String cep = "";

    // preços cadastrados pela clínica
    private List<ItemOrcamento> precos = new ArrayList<>();

    public Clinica(String nome, String endereco, String telefone, double latitude, double longitude, Veterinario responsavel) {
        this.nome = nome;
        this.endereco = endereco;
        this.telefone = telefone;
        this.latitude = latitude;
        this.longitude = longitude;
        this.responsavel = responsavel;
    }

    // Cópia da tabela de preços da clínica
    public List<ItemOrcamento> getPrecos() {
        return new ArrayList<>(precos);
    }

    public void setPrecos(List<ItemOrcamento> lista) {
        this.precos = lista == null ? new ArrayList<ItemOrcamento>() : new ArrayList<>(lista);
    }

    // chave usada nas avaliações
    public String getChave() {
        return "app:" + (serverId > 0 ? String.valueOf(serverId) : id);
    }

    public String getHorarioFuncionamento() {
        return horarioFuncionamento;
    }

    // define o horário em texto livre
    public void setHorarioFuncionamento(String horarioFuncionamento) {
        this.horarioFuncionamento = horarioFuncionamento == null ? "" : horarioFuncionamento;
        this.horaAbertura = "";
        this.horaFechamento = "";
        this.diasAbertos = new boolean[7];
        this.aberto24h = false;
    }

    // define abertura, fechamento e dias
    public void setHorario(boolean aberto24h, String abertura, String fechamento, boolean[] dias) {
        this.aberto24h = aberto24h;
        this.horaAbertura = (aberto24h || abertura == null) ? "" : abertura;
        this.horaFechamento = (aberto24h || fechamento == null) ? "" : fechamento;
        this.diasAbertos = (dias != null && dias.length == 7) ? dias.clone() : new boolean[7];
        this.horarioFuncionamento = HorarioUtils.montar(aberto24h, horaAbertura, horaFechamento, diasAbertos);
    }

    public void setHorario(String abertura, String fechamento, boolean[] dias) {
        setHorario(false, abertura, fechamento, dias);
    }

    public boolean isAberto24h() {
        return aberto24h;
    }

    public String getCep() {
        return cep;
    }

    public void setCep(String cep) {
        this.cep = cep == null ? "" : cep.replaceAll("\\D", "");
    }

    public String getHoraAbertura() {
        return horaAbertura;
    }

    public String getHoraFechamento() {
        return horaFechamento;
    }

    // cópia dos dias (0 = segunda)
    public boolean[] getDiasAbertos() {
        return diasAbertos.clone();
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero == null ? "" : numero.trim();
    }

    // endereço com o número, para exibir
    public String getEnderecoCompleto() {
        return com.example.petcare.util.CepUtils.enderecoComNumero(endereco, numero, true);
    }

    public String getEndereco() {
        return endereco;
    }

    public void setEndereco(String endereco) {
        this.endereco = endereco;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public Veterinario getResponsavel() {
        return responsavel;
    }

    public void setResponsavel(Veterinario responsavel) {
        this.responsavel = responsavel;
    }

    @Override
    public String toString() {
        return nome + " - " + endereco;
    }

    public long getServerId() {
        return serverId;
    }

    public void setServerId(long serverId) {
        this.serverId = serverId;
    }
}
