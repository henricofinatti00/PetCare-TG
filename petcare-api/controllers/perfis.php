<?php
// perfil resumido de quem está no chat

function tipoDoPerfil($tipo) {
    $t = strtoupper((string)$tipo);
    if ($t !== 'TUTOR' && $t !== 'VETERINARIO') fail(400, "O tipo deve ser 'tutor' ou 'veterinario'");
    return $t;
}

function podeVerPerfil(array $u, $tipoAlvo, $idAlvo) {
    if ($u['tipo'] === $tipoAlvo && $u['id'] === $idAlvo) return true;
    // o alvo iniciou um atendimento e eu sou o veterinário dele
    if ($u['tipo'] === 'VETERINARIO' &&
        q('SELECT 1 FROM conversa WHERE autor_tipo = ? AND autor_id = ? AND veterinario_id = ? LIMIT 1',
          [$tipoAlvo, $idAlvo, $u['id']])->fetchColumn()) return true;
    // o alvo é o veterinário do atendimento que eu iniciei
    if ($tipoAlvo === 'VETERINARIO' &&
        q('SELECT 1 FROM conversa WHERE autor_tipo = ? AND autor_id = ? AND veterinario_id = ? LIMIT 1',
          [$u['tipo'], $u['id'], $idAlvo])->fetchColumn()) return true;
    return false;
}

function acessoAoPerfil($tipo, $id) {
    $u = usuarioAtual();
    $t = tipoDoPerfil($tipo);
    $idAlvo = (int)$id;
    if (!podeVerPerfil($u, $t, $idAlvo)) fail(403, 'Você não tem acesso a este perfil');
    return [$t, $idAlvo];
}

function fotoDoPerfil($tipo, $id) {
    list($t, $idAlvo) = acessoAoPerfil($tipo, $id);
    $tabela = $t === 'TUTOR' ? 'tutor' : 'veterinario';
    $f = q("SELECT foto_uri FROM $tabela WHERE id = ?", [$idAlvo])->fetchColumn();
    if ($f === false) fail(404, 'Perfil não encontrado');
    out(['foto_uri' => ($f === null || $f === '') ? null : $f]);
}

function resumoDoPerfil($tipo, $id) {
    list($t, $idAlvo) = acessoAoPerfil($tipo, $id);

    if ($t === 'TUTOR') {
        $p = q('SELECT id, nome, foto_uri, criado_em FROM tutor WHERE id = ?', [$idAlvo])->fetch();
        if (!$p) fail(404, 'Perfil não encontrado');
        $animais = q('SELECT id, tutor_id, nome, especie, raca, idade, porte, descricao, foto_uri
                      FROM animal WHERE tutor_id = ? ORDER BY nome', [$idAlvo])->fetchAll();
        out(['tipo' => 'TUTOR', 'id' => (int)$p['id'], 'nome' => $p['nome'], 'foto_uri' => $p['foto_uri'] ?: null,
             'membro_desde' => $p['criado_em'], 'animais' => array_map('formatarAnimal', $animais)]);
    }

    $p = q('SELECT id, nome, crmv, especialidade, idade, foto_uri FROM veterinario WHERE id = ?', [$idAlvo])->fetch();
    if (!$p) fail(404, 'Perfil não encontrado');
    $clinica = q("SELECT c.nome FROM clinica c WHERE c.responsavel_id = ?
                  UNION
                  SELECT c.nome FROM solicitacao_vinculo s JOIN clinica c ON c.id = s.clinica_id
                  WHERE s.veterinario_id = ? AND s.status = 'APROVADA' LIMIT 1", [$idAlvo, $idAlvo])->fetchColumn();
    out(['tipo' => 'VETERINARIO', 'id' => (int)$p['id'], 'nome' => $p['nome'], 'foto_uri' => $p['foto_uri'] ?: null,
         'crmv' => $p['crmv'], 'especialidade' => $p['especialidade'], 'idade' => (int)$p['idade'],
         'clinica' => $clinica ?: null]);
}
