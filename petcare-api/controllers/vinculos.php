<?php
// Vínculo veterinário clínica (a clínica precisa aprovar)

function vinculoDoVet($vetId) {
    $s = q('SELECT s.id, s.status, s.clinica_id, c.nome AS clinica_nome
            FROM solicitacao_vinculo s JOIN clinica c ON c.id = s.clinica_id
            WHERE s.veterinario_id = ?', [$vetId])->fetch();
    if (!$s) return null;
    return ['id' => (int)$s['id'], 'status' => $s['status'],
            'clinica_id' => (int)$s['clinica_id'], 'clinica_nome' => $s['clinica_nome']];
}

function meuVinculo() {
    out(vinculoDoVet(exigirVet()));
}

function solicitarVinculo() {
    $vet = exigirVet();
    $clinicaId = inteiro(body(), 'clinica_id', 1, 2147483647);
    if (!q('SELECT 1 FROM clinica WHERE id = ?', [$clinicaId])->fetchColumn()) fail(404, 'Clínica não encontrada');

    // substitui qualquer pedido anterior
    $anterior = vinculoDoVet($vet);
    q('DELETE FROM solicitacao_vinculo WHERE veterinario_id = ?', [$vet]);
    if ($anterior && $anterior['clinica_id'] !== $clinicaId) transferirConversas($vet, $anterior['clinica_id']);
    q("INSERT INTO solicitacao_vinculo (veterinario_id, clinica_id, status) VALUES (?, ?, 'PENDENTE')", [$vet, $clinicaId]);
    out(vinculoDoVet($vet), 201);
}

// pedidos pendentes para as clínicas dele
function pendentesDoResponsavel($vet) {
    $l = q("SELECT s.id, s.criada_em, v.id AS vet_id, v.nome AS vet_nome, v.crmv, v.especialidade,
                   c.id AS clinica_id, c.nome AS clinica_nome
            FROM solicitacao_vinculo s
            JOIN clinica c ON c.id = s.clinica_id
            JOIN veterinario v ON v.id = s.veterinario_id
            WHERE s.status = 'PENDENTE' AND c.responsavel_id = ?
            ORDER BY s.criada_em", [$vet])->fetchAll();
    return array_map(function ($r) {
        return [
            'id' => (int)$r['id'], 'criada_em' => $r['criada_em'],
            'veterinario' => ['id' => (int)$r['vet_id'], 'nome' => $r['vet_nome'], 'crmv' => $r['crmv'], 'especialidade' => $r['especialidade']],
            'clinica' => ['id' => (int)$r['clinica_id'], 'nome' => $r['clinica_nome']],
        ];
    }, $l);
}

function vinculosPendentes() {
    out(pendentesDoResponsavel(exigirVet()));
}

function responderVinculo($id, $aprovar) {
    $vet = exigirVet();
    $s = q('SELECT s.id, s.status, s.veterinario_id, c.responsavel_id
            FROM solicitacao_vinculo s JOIN clinica c ON c.id = s.clinica_id WHERE s.id = ?', [(int)$id])->fetch();
    if (!$s) fail(404, 'Pedido não encontrado');
    if ((int)$s['responsavel_id'] !== $vet) fail(403, 'Só o responsável pela clínica pode responder o pedido');
    if ($s['status'] !== 'PENDENTE') fail(409, 'Esse pedido já foi respondido');

    q('UPDATE solicitacao_vinculo SET status = ?, respondida_em = NOW() WHERE id = ?',
      [$aprovar ? 'APROVADA' : 'RECUSADA', (int)$id]);
    if ($aprovar) q('UPDATE veterinario SET trabalha_em_clinica = 1 WHERE id = ?', [(int)$s['veterinario_id']]);
    out(['ok' => true, 'status' => $aprovar ? 'APROVADA' : 'RECUSADA']);
}

function aprovarVinculo($id) { responderVinculo($id, true); }
function recusarVinculo($id) { responderVinculo($id, false); }

// Cancela o pedido pendente ou desfaz o vínculo já aprovado
function removerMeuVinculo() {
    $vet = exigirVet();
    $v = vinculoDoVet($vet);
    q('DELETE FROM solicitacao_vinculo WHERE veterinario_id = ?', [$vet]);
    if ($v) transferirConversas($vet, $v['clinica_id']); // os atendimentos dele passam para outro integrante
    out(['ok' => true]);
}

// Integrantes da clínica (só o responsável vê e desvincula)
function clinicaDoResponsavel($id) {
    $vet = exigirVet();
    $c = q('SELECT id, responsavel_id FROM clinica WHERE id = ?', [(int)$id])->fetch();
    if (!$c) fail(404, 'Clínica não encontrada');
    if ((int)$c['responsavel_id'] !== $vet) fail(403, 'Só o responsável pela clínica gerencia os integrantes');
    return $c;
}

// responsável + vinculados, com atendimentos em andamento
function integrantesDaClinica($id) {
    $c = clinicaDoResponsavel($id);
    $dono = (int)$c['responsavel_id'];
    $l = q("SELECT v.id, v.nome, v.crmv, v.especialidade,
                   (SELECT COUNT(*) FROM conversa cv
                     WHERE cv.veterinario_id = v.id AND cv.clinica_id = ? AND cv.status IN ('AGUARDANDO', 'EM_ANDAMENTO')) AS em_andamento
            FROM veterinario v
            WHERE v.id = ? OR v.id IN (SELECT veterinario_id FROM solicitacao_vinculo WHERE clinica_id = ? AND status = 'APROVADA')
            ORDER BY (v.id = ?) DESC, v.nome", [(int)$c['id'], $dono, (int)$c['id'], $dono])->fetchAll();
    out(array_map(function ($r) use ($dono) {
        return ['veterinario_id' => (int)$r['id'], 'nome' => $r['nome'], 'crmv' => $r['crmv'],
                'especialidade' => $r['especialidade'], 'responsavel' => (int)$r['id'] === $dono,
                'em_andamento' => (int)$r['em_andamento']];
    }, $l));
}

// desvincula e passa os atendimentos para outro
function desvincularIntegrante($id, $vetId) {
    $c = clinicaDoResponsavel($id);
    $vetId = (int)$vetId;
    if ($vetId === (int)$c['responsavel_id']) fail(422, 'O responsável pela clínica não pode ser desvinculado');

    $s = q("SELECT id FROM solicitacao_vinculo WHERE clinica_id = ? AND veterinario_id = ? AND status = 'APROVADA'",
           [(int)$c['id'], $vetId])->fetchColumn();
    if (!$s) fail(404, 'Esse veterinário não está vinculado a esta clínica');

    db()->beginTransaction();
    try {
        q('DELETE FROM solicitacao_vinculo WHERE id = ?', [(int)$s]);
        transferirConversas($vetId, (int)$c['id']);
        db()->commit();
    } catch (Exception $e) {
        if (db()->inTransaction()) db()->rollBack();
        throw $e;
    }
    out(['ok' => true]);
}
