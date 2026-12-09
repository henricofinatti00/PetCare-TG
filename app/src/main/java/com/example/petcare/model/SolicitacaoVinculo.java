package com.example.petcare.model;

// pedido de vínculo com uma clínica
public class SolicitacaoVinculo {

    private long serverId; // id no banco (0 = não salvo)

    public enum Status { PENDENTE, APROVADA, RECUSADA }

    private final Veterinario veterinario;
    private final Clinica clinica;
    private Status status = Status.PENDENTE;

    public SolicitacaoVinculo(Veterinario veterinario, Clinica clinica) {
        this.veterinario = veterinario;
        this.clinica = clinica;
    }

    public Veterinario getVeterinario() { return veterinario; }
    public Clinica getClinica() { return clinica; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public long getServerId() {
        return serverId;
    }

    public void setServerId(long serverId) {
        this.serverId = serverId;
    }
}
