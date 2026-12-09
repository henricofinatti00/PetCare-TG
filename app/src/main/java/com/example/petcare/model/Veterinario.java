package com.example.petcare.model;

public class Veterinario {

    private long serverId; // id no banco (0 = não salvo)

    private String nome;
    private String cpf;
    private String crmv;
    private String emailProfissional;
    private String senha;
    private String fotoUri;

    // Dados do perfil profissional
    private int idade;                      // 0 = não informada
    private String especialidade;
    private boolean trabalhaEmClinica;      // false = autônomo
    private Clinica clinicaVinculada;       // só preenchida depois que a clínica aprovar

    public Veterinario(String nome, String cpf, String crmv, String emailProfissional, String senha) {
        this.nome = nome;
        this.cpf = cpf;
        this.crmv = crmv;
        this.emailProfissional = emailProfissional;
        this.senha = senha;
    }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }

    public String getCrmv() { return crmv; }
    public void setCrmv(String crmv) { this.crmv = crmv; }

    public String getEmailProfissional() { return emailProfissional; }
    public void setEmailProfissional(String emailProfissional) { this.emailProfissional = emailProfissional; }

    public String getSenha() { return senha; }
    public void setSenha(String senha) { this.senha = senha; }

    public String getFotoUri() { return fotoUri; }
    public void setFotoUri(String fotoUri) { this.fotoUri = fotoUri; }

    public int getIdade() { return idade; }
    public void setIdade(int idade) { this.idade = idade; }

    public String getEspecialidade() { return especialidade; }
    public void setEspecialidade(String especialidade) { this.especialidade = especialidade; }

    public boolean isTrabalhaEmClinica() { return trabalhaEmClinica; }
    public void setTrabalhaEmClinica(boolean trabalhaEmClinica) { this.trabalhaEmClinica = trabalhaEmClinica; }

    public Clinica getClinicaVinculada() { return clinicaVinculada; }
    public void setClinicaVinculada(Clinica clinicaVinculada) { this.clinicaVinculada = clinicaVinculada; }

    @Override
    public String toString() {
        return nome;
    }

    public long getServerId() {
        return serverId;
    }

    public void setServerId(long serverId) {
        this.serverId = serverId;
    }
}
