<?php
// Cadastro, login e perfil

function dadosTutor($id) {
    $t = q('SELECT id, nome, cpf, email, foto_uri FROM tutor WHERE id = ?', [$id])->fetch();
    if (!$t) return null;
    $t['id'] = (int)$t['id'];
    $t['tipo'] = 'TUTOR';
    return $t;
}

function dadosVet($id) {
    $v = q('SELECT id, nome, cpf, crmv, email_profissional, foto_uri, idade, especialidade, trabalha_em_clinica
            FROM veterinario WHERE id = ?', [$id])->fetch();
    if (!$v) return null;
    $v['id'] = (int)$v['id'];
    $v['idade'] = (int)$v['idade'];
    $v['trabalha_em_clinica'] = (bool)$v['trabalha_em_clinica'];
    $v['tipo'] = 'VETERINARIO';
    $v['vinculo'] = vinculoDoVet($id);
    return $v;
}

function cadastrarTutor() {
    $d = body();
    $nome  = texto($d, 'nome', 120);
    $cpf   = cpfDoBody($d);
    $email = emailDoBody($d, 'email');
    $senha = senhaDoBody($d);

    if (q('SELECT 1 FROM tutor WHERE cpf = ?', [$cpf])->fetchColumn()) fail(409, 'Já existe um tutor com esse CPF');
    if (q('SELECT 1 FROM tutor WHERE email = ?', [$email])->fetchColumn()) fail(409, 'Já existe um tutor com esse e-mail');

    q('INSERT INTO tutor (nome, cpf, email, senha_hash) VALUES (?, ?, ?, ?)',
      [$nome, $cpf, $email, password_hash($senha, PASSWORD_BCRYPT)]);
    $id = (int)db()->lastInsertId();
    out(['token' => criarSessao('TUTOR', $id), 'usuario' => dadosTutor($id)], 201);
}

function cadastrarVet() {
    $d = body();
    $nome  = texto($d, 'nome', 120);
    $cpf   = cpfDoBody($d);
    $crmv  = strtoupper(texto($d, 'crmv', 20));
    $email = emailDoBody($d, 'email_profissional');
    $senha = senhaDoBody($d);

    if (q('SELECT 1 FROM veterinario WHERE cpf = ?', [$cpf])->fetchColumn()) fail(409, 'Já existe um veterinário com esse CPF');
    if (q('SELECT 1 FROM veterinario WHERE crmv = ?', [$crmv])->fetchColumn()) fail(409, 'Esse CRMV já está cadastrado');
    if (q('SELECT 1 FROM veterinario WHERE email_profissional = ?', [$email])->fetchColumn()) fail(409, 'Já existe um veterinário com esse e-mail');

    q('INSERT INTO veterinario (nome, cpf, crmv, email_profissional, senha_hash) VALUES (?, ?, ?, ?, ?)',
      [$nome, $cpf, $crmv, $email, password_hash($senha, PASSWORD_BCRYPT)]);
    $id = (int)db()->lastInsertId();
    out(['token' => criarSessao('VETERINARIO', $id), 'usuario' => dadosVet($id)], 201);
}

// igual ao LoginActivity: CPF e senha
function login() {
    $d = body();
    $cpf   = cpfDoBody($d);
    $senha = texto($d, 'senha', 100);
    $tipo  = isset($d['tipo']) ? strtoupper((string)$d['tipo']) : null;
    if ($tipo !== null && !in_array($tipo, ['TUTOR', 'VETERINARIO'], true)) fail(422, "tipo deve ser TUTOR ou VETERINARIO");

    $achouCpf = false;

    if ($tipo === null || $tipo === 'TUTOR') {
        $t = q('SELECT id, senha_hash FROM tutor WHERE cpf = ?', [$cpf])->fetch();
        if ($t) {
            $achouCpf = true;
            if (password_verify($senha, $t['senha_hash'])) {
                out(['token' => criarSessao('TUTOR', (int)$t['id']), 'usuario' => dadosTutor((int)$t['id'])]);
            }
        }
    }
    if ($tipo === null || $tipo === 'VETERINARIO') {
        $v = q('SELECT id, senha_hash FROM veterinario WHERE cpf = ?', [$cpf])->fetch();
        if ($v) {
            $achouCpf = true;
            if (password_verify($senha, $v['senha_hash'])) {
                out(['token' => criarSessao('VETERINARIO', (int)$v['id']), 'usuario' => dadosVet((int)$v['id'])]);
            }
        }
    }
    fail($achouCpf ? 401 : 404, $achouCpf ? 'Senha incorreta' : 'CPF não cadastrado');
}

function logout() {
    $token = tokenDaRequisicao();
    if ($token) q('DELETE FROM sessao WHERE token_hash = ?', [hash('sha256', $token)]);
    out(['ok' => true]);
}

function me() {
    $u = usuarioAtual();
    out($u['tipo'] === 'TUTOR' ? dadosTutor($u['id']) : dadosVet($u['id']));
}

// foto de perfil em base64 (vazio remove)
function fotoDoBody(array $d) {
    $v = $d['foto_uri'] ?? null;
    if ($v === null || $v === '') return null;
    if (!is_string($v)) fail(422, "Campo 'foto_uri' inválido");
    if (strlen($v) > 700000) fail(422, 'Foto muito grande');
    $virgula = strpos($v, ',');
    $cabecalho = $virgula === false ? '' : substr($v, 0, $virgula);
    if (!in_array($cabecalho, ['data:image/jpeg;base64', 'data:image/png;base64', 'data:image/webp;base64'], true)
        || base64_decode(substr($v, $virgula + 1), true) === false) {
        fail(422, 'A foto deve ser uma imagem JPEG, PNG ou WEBP em base64');
    }
    return $v;
}

function atualizarPerfil() {
    $u = usuarioAtual();
    $d = body();

    if ($u['tipo'] === 'TUTOR') {
        $nome = array_key_exists('nome', $d) ? texto($d, 'nome', 120) : null;
        $foto = array_key_exists('foto_uri', $d) ? fotoDoBody($d) : null;
        if (array_key_exists('nome', $d)) q('UPDATE tutor SET nome = ? WHERE id = ?', [$nome, $u['id']]);
        if (array_key_exists('foto_uri', $d)) q('UPDATE tutor SET foto_uri = ? WHERE id = ?', [$foto, $u['id']]);
        out(dadosTutor($u['id']));
    }

    // veterinário: nome, idade, especialidade e foto
    if (array_key_exists('nome', $d))
        q('UPDATE veterinario SET nome = ? WHERE id = ?', [texto($d, 'nome', 120), $u['id']]);
    if (array_key_exists('idade', $d))
        q('UPDATE veterinario SET idade = ? WHERE id = ?', [inteiro($d, 'idade', 0, 120, 0), $u['id']]);
    if (array_key_exists('especialidade', $d))
        q('UPDATE veterinario SET especialidade = ? WHERE id = ?', [texto($d, 'especialidade', 100, false), $u['id']]);
    if (array_key_exists('foto_uri', $d))
        q('UPDATE veterinario SET foto_uri = ? WHERE id = ?', [fotoDoBody($d), $u['id']]);
    if (array_key_exists('trabalha_em_clinica', $d)) {
        $em = filter_var($d['trabalha_em_clinica'], FILTER_VALIDATE_BOOLEAN) ? 1 : 0;
        q('UPDATE veterinario SET trabalha_em_clinica = ? WHERE id = ?', [$em, $u['id']]);
        if ($em === 0) q('DELETE FROM solicitacao_vinculo WHERE veterinario_id = ?', [$u['id']]); // autônomo: desfaz vínculo
    }
    out(dadosVet($u['id']));
}
