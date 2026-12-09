<?php
// chat entre um usuário e UM veterinário da clínica

function vetAtendeClinica($vetId, $clinicaId) {
    return (bool)q("SELECT 1 FROM clinica c WHERE c.id = ? AND (c.responsavel_id = ? OR EXISTS (
                      SELECT 1 FROM solicitacao_vinculo s
                      WHERE s.clinica_id = c.id AND s.veterinario_id = ? AND s.status = 'APROVADA'))",
                   [(int)$clinicaId, (int)$vetId, (int)$vetId])->fetchColumn();
}

// veterinário com menos atendimentos em andamento
function escolherAtendente($clinicaId) {
    $id = q("SELECT v.id,
                    (SELECT COUNT(*) FROM conversa cv
                      WHERE cv.veterinario_id = v.id AND cv.status IN ('AGUARDANDO', 'EM_ANDAMENTO')) AS carga
             FROM veterinario v
             WHERE v.id = (SELECT responsavel_id FROM clinica WHERE id = ?)
                OR v.id IN (SELECT veterinario_id FROM solicitacao_vinculo WHERE clinica_id = ? AND status = 'APROVADA')
             ORDER BY carga ASC, RAND() LIMIT 1", [(int)$clinicaId, (int)$clinicaId])->fetchColumn();
    if (!$id) fail(422, 'Esta clínica não tem veterinários disponíveis no momento');
    return (int)$id;
}

function parametroApos() {
    return (isset($_GET['apos']) && ctype_digit((string)$_GET['apos'])) ? (int)$_GET['apos'] : 0;
}

function formatarMensagem(array $m, $meuLado) {
    return [
        'id'             => (int)$m['id'],
        'texto'          => $m['texto'],
        'criada_em'      => $m['criada_em'],
        'minha'          => $m['lado'] === $meuLado,
        'remetente_nome' => ($m['lado'] === 'CLINICA' && !empty($m['vet_nome'])) ? 'Dr(a). ' . $m['vet_nome'] : null,
    ];
}

function listarMensagens($conversaId, $meuLado, $apos) {
    $l = q('SELECT m.id, m.lado, m.texto, m.criada_em, v.nome AS vet_nome
            FROM mensagem m LEFT JOIN veterinario v ON v.id = m.veterinario_id
            WHERE m.conversa_id = ? AND m.id > ? ORDER BY m.id LIMIT 500', [(int)$conversaId, (int)$apos])->fetchAll();
    return array_map(function ($m) use ($meuLado) { return formatarMensagem($m, $meuLado); }, $l);
}

function gravarMensagem($conversaId, $lado, $vetId, $texto, $meuLado) {
    q('INSERT INTO mensagem (conversa_id, lado, veterinario_id, texto) VALUES (?, ?, ?, ?)',
      [(int)$conversaId, $lado, $vetId, $texto]);
    $id = (int)db()->lastInsertId();
    q('UPDATE conversa SET ultima_em = NOW() WHERE id = ?', [(int)$conversaId]);
    $m = q('SELECT m.id, m.lado, m.texto, m.criada_em, v.nome AS vet_nome
            FROM mensagem m LEFT JOIN veterinario v ON v.id = m.veterinario_id WHERE m.id = ?', [$id])->fetch();
    return formatarMensagem($m, $meuLado);
}

// "AUTOR" ou "ATENDENTE"; null = não participa
function papelNaConversa(array $c, array $u) {
    if ($c['autor_tipo'] === $u['tipo'] && (int)$c['autor_id'] === $u['id']) return 'AUTOR';
    if ($u['tipo'] === 'VETERINARIO' && $c['veterinario_id'] !== null && (int)$c['veterinario_id'] === $u['id']) return 'ATENDENTE';
    return null;
}

function carregarConversa($id) {
    $u = usuarioAtual();
    $c = q('SELECT id, clinica_id, autor_tipo, autor_id, veterinario_id, status FROM conversa WHERE id = ?', [(int)$id])->fetch();
    if (!$c) fail(404, 'Conversa não encontrada');
    $papel = papelNaConversa($c, $u);
    if (!$papel) fail(403, 'Você não participa desta conversa');
    return [$u, $c, $papel];
}

// quem está do outro lado (nome e hash da foto)
function contraparteDe(array $c, $papel) {
    if ($papel === 'AUTOR') {
        if (empty($c['veterinario_id'])) return null;
        $tipo = 'VETERINARIO';
        $id = (int)$c['veterinario_id'];
    } else {
        $tipo = $c['autor_tipo'];
        $id = (int)$c['autor_id'];
    }
    $tabela = $tipo === 'TUTOR' ? 'tutor' : 'veterinario';
    $r = q("SELECT nome, MD5(IFNULL(foto_uri, '')) AS h, (foto_uri IS NOT NULL AND foto_uri <> '') AS tem
            FROM $tabela WHERE id = ?", [$id])->fetch();
    if (!$r) return null;
    return ['tipo' => $tipo, 'id' => $id, 'nome' => ($tipo === 'VETERINARIO' ? 'Dr(a). ' : '') . $r['nome'],
            'foto_hash' => $r['tem'] ? $r['h'] : ''];
}

// Animais do atendimento (para quais pets é a consulta)
function animaisDoBody(array $d) {
    $v = $d['animais'] ?? [];
    if (!is_array($v)) fail(422, "O campo 'animais' deve ser uma lista de ids");
    $ids = [];
    foreach ($v as $x) {
        $i = (int)$x;
        if ($i > 0) $ids[$i] = $i;
    }
    if (count($ids) > 20) fail(422, 'No máximo 20 animais por atendimento');
    return array_values($ids);
}

// tutor com pets escolhe pelo menos um (e são dele)
function vincularAnimais($conversaId, array $u, array $ids) {
    if ($u['tipo'] !== 'TUTOR') return; // só tutores têm pets
    $meus = array_map('intval', q('SELECT id FROM animal WHERE tutor_id = ?', [$u['id']])->fetchAll(PDO::FETCH_COLUMN));
    if ($meus && !$ids) fail(422, 'Escolha para qual animal é a consulta');
    foreach ($ids as $i) {
        if (!in_array($i, $meus, true)) fail(422, 'Animal inválido');
        q('INSERT INTO conversa_animal (conversa_id, animal_id) VALUES (?, ?)', [(int)$conversaId, $i]);
    }
}

// só os nomes; detalhes em /conversas/{id}/animais
function animaisDaConversa($conversaId) {
    $l = q('SELECT a.id, a.nome FROM conversa_animal ca JOIN animal a ON a.id = ca.animal_id
            WHERE ca.conversa_id = ? ORDER BY a.nome', [(int)$conversaId])->fetchAll();
    return array_map(function ($a) { return ['id' => (int)$a['id'], 'nome' => $a['nome']]; }, $l);
}

function animaisDoAtendimento($id) {
    list($u, $c, $papel) = carregarConversa($id); // só participa quem tem acesso à conversa
    $l = q('SELECT a.id, a.tutor_id, a.nome, a.especie, a.raca, a.idade, a.porte, a.descricao, a.foto_uri
            FROM conversa_animal ca JOIN animal a ON a.id = ca.animal_id
            WHERE ca.conversa_id = ? ORDER BY a.nome', [(int)$c['id']])->fetchAll();
    out(array_map('formatarAnimal', $l));
}

function nomeDoAtendente($vetId) {
    if (!$vetId) return null;
    $n = q('SELECT nome FROM veterinario WHERE id = ?', [(int)$vetId])->fetchColumn();
    return $n ? 'Dr(a). ' . $n : null;
}

// se o veterinário saiu da clínica, passa para outro
function garantirAtendente($conversaId, $clinicaId, $vetAtualId) {
    if ($vetAtualId && vetAtendeClinica((int)$vetAtualId, (int)$clinicaId)) return (int)$vetAtualId;
    $novo = escolherAtendente($clinicaId);
    q('UPDATE conversa SET veterinario_id = ? WHERE id = ?', [$novo, (int)$conversaId]);
    return $novo;
}

// Quem escreve para a clínica
function clinicaDoChat($chaveBruta) {
    $u = usuarioAtual();
    $chave = resolverChave($chaveBruta); // 400 se inválida, 404 se a clínica "app:" não existe
    if (strpos($chave, 'app:') !== 0) {
        fail(422, 'Essa clínica ainda não usa o PetCare. Use a opção de ligar.');
    }
    $clinicaId = (int)substr($chave, 4);
    if ($u['tipo'] === 'VETERINARIO' && vetAtendeClinica($u['id'], $clinicaId)) {
        fail(422, 'Você faz parte desta clínica. Os atendimentos dela aparecem na aba Chats.');
    }
    return [$u, $clinicaId];
}

function ultimoAtendimento($clinicaId, array $u) {
    return q('SELECT id, veterinario_id, status FROM conversa
              WHERE clinica_id = ? AND autor_tipo = ? AND autor_id = ? ORDER BY id DESC LIMIT 1',
             [$clinicaId, $u['tipo'], $u['id']])->fetch();
}

// abre atendimento novo (guarda só o anterior)
function novoAtendimento($clinicaId, array $u) {
    $manter = q('SELECT id FROM conversa WHERE clinica_id = ? AND autor_tipo = ? AND autor_id = ? ORDER BY id DESC LIMIT 1',
                [$clinicaId, $u['tipo'], $u['id']])->fetchColumn();
    if ($manter) {
        q('DELETE FROM conversa WHERE clinica_id = ? AND autor_tipo = ? AND autor_id = ? AND id < ?',
          [$clinicaId, $u['tipo'], $u['id'], (int)$manter]);
    }
    $vet = escolherAtendente($clinicaId);
    q("INSERT INTO conversa (clinica_id, autor_tipo, autor_id, veterinario_id, status) VALUES (?, ?, ?, ?, 'AGUARDANDO')",
      [$clinicaId, $u['tipo'], $u['id'], $vet]);
    return (int)db()->lastInsertId();
}

function minhasMensagensComClinica($chave) {
    list($u, $clinicaId) = clinicaDoChat($chave);
    $c = ultimoAtendimento($clinicaId, $u);
    if (!$c || $c['status'] === 'ENCERRADA') { // nada aberto: a tela fica vazia até o usuário escrever
        out(['conversa_id' => null, 'status' => null, 'papel' => 'AUTOR', 'atendente_nome' => null, 'contraparte' => null, 'animais' => [], 'mensagens' => []]);
    }
    out(['conversa_id' => (int)$c['id'], 'status' => $c['status'], 'papel' => 'AUTOR',
         'atendente_nome' => nomeDoAtendente($c['veterinario_id']),
         'contraparte' => contraparteDe($c, 'AUTOR'),
         'animais' => animaisDaConversa($c['id']),
         'mensagens' => listarMensagens($c['id'], 'AUTOR', parametroApos())]);
}

function enviarMensagemClinica($chave) {
    list($u, $clinicaId) = clinicaDoChat($chave);
    $d = body();
    $texto = texto($d, 'texto', 1000);
    $animais = animaisDoBody($d);

    db()->beginTransaction();
    try {
        $c = ultimoAtendimento($clinicaId, $u);
        if ($c && $c['status'] !== 'ENCERRADA') {
            $id = (int)$c['id'];
            garantirAtendente($id, $clinicaId, $c['veterinario_id']);
        } else {
            $id = novoAtendimento($clinicaId, $u);
            vincularAnimais($id, $u, $animais); // os animais valem para o atendimento novo
        }
        $m = gravarMensagem($id, 'AUTOR', null, $texto, 'AUTOR');
        $status = q('SELECT status FROM conversa WHERE id = ?', [$id])->fetchColumn();
        db()->commit();
    } catch (Exception $e) {
        if (db()->inTransaction()) db()->rollBack();
        throw $e;
    }
    out(array_merge($m, ['conversa_id' => $id, 'status' => $status]), 201);
}

// conversa aberta pela lista
function mensagensDaConversa($id) {
    list($u, $c, $papel) = carregarConversa($id);
    out(['conversa_id' => (int)$c['id'], 'status' => $c['status'], 'papel' => $papel,
         'atendente_nome' => nomeDoAtendente($c['veterinario_id']),
         'contraparte' => contraparteDe($c, $papel),
         'animais' => animaisDaConversa($c['id']),
         'mensagens' => listarMensagens($c['id'], $papel === 'AUTOR' ? 'AUTOR' : 'CLINICA', parametroApos())]);
}

function responderConversa($id) {
    list($u, $c, $papel) = carregarConversa($id);
    if ($c['status'] === 'ENCERRADA') {
        fail(409, $papel === 'AUTOR'
            ? 'Este atendimento foi encerrado. Toque em Contatar na clínica para abrir um novo.'
            : 'Este atendimento está encerrado. Reabra para continuar.');
    }
    $texto = texto(body(), 'texto', 1000);

    if ($papel === 'AUTOR') {
        garantirAtendente($c['id'], $c['clinica_id'], $c['veterinario_id']);
        $m = gravarMensagem($c['id'], 'AUTOR', null, $texto, 'AUTOR');
    } else {
        $m = gravarMensagem($c['id'], 'CLINICA', $u['id'], $texto, 'CLINICA');
        if ($c['status'] === 'AGUARDANDO') { // primeira resposta do veterinário
            q("UPDATE conversa SET status = 'EM_ANDAMENTO' WHERE id = ?", [(int)$c['id']]);
        }
    }
    $status = q('SELECT status FROM conversa WHERE id = ?', [(int)$c['id']])->fetchColumn();
    out(array_merge($m, ['conversa_id' => (int)$c['id'], 'status' => $status]), 201);
}

// Status (quem decide é o veterinário do atendimento)
function encerrarConversa($id) {
    list($u, $c, $papel) = carregarConversa($id);
    if ($papel !== 'ATENDENTE') fail(403, 'Só o veterinário do atendimento pode encerrá-lo');
    q("UPDATE conversa SET status = 'ENCERRADA', ultima_em = NOW() WHERE id = ?", [(int)$c['id']]);
    out(['ok' => true, 'status' => 'ENCERRADA']);
}

function reabrirConversa($id) {
    list($u, $c, $papel) = carregarConversa($id);
    if ($papel !== 'ATENDENTE') fail(403, 'Só o veterinário do atendimento pode reabri-lo');
    if ($c['status'] !== 'ENCERRADA') out(['ok' => true, 'status' => $c['status']]);

    $maisNovo = q('SELECT 1 FROM conversa WHERE clinica_id = ? AND autor_tipo = ? AND autor_id = ? AND id > ?',
                  [(int)$c['clinica_id'], $c['autor_tipo'], (int)$c['autor_id'], (int)$c['id']])->fetchColumn();
    if ($maisNovo) fail(409, 'Não dá para reabrir: o usuário já abriu um novo atendimento');

    q("UPDATE conversa SET status = 'EM_ANDAMENTO', ultima_em = NOW() WHERE id = ?", [(int)$c['id']]);
    out(['ok' => true, 'status' => 'EM_ANDAMENTO']);
}

// Lista (aba Chats)
function ultimaMensagemDe($conversaId) {
    $t = q('SELECT texto FROM mensagem WHERE conversa_id = ? ORDER BY id DESC LIMIT 1', [(int)$conversaId])->fetchColumn();
    return $t === false ? '' : $t;
}

function listarConversas() {
    $u = usuarioAtual();
    $vetId = $u['tipo'] === 'VETERINARIO' ? $u['id'] : 0; // 0 nunca bate com um veterinário
    $l = q('SELECT cv.id, cv.clinica_id, cv.autor_tipo, cv.autor_id, cv.veterinario_id, cv.status, cv.ultima_em,
                   c.nome AS clinica_nome
            FROM conversa cv JOIN clinica c ON c.id = cv.clinica_id
            WHERE (cv.autor_tipo = ? AND cv.autor_id = ?) OR cv.veterinario_id = ?',
           [$u['tipo'], $u['id'], $vetId])->fetchAll();

    $res = [];
    foreach ($l as $r) {
        $papel = papelNaConversa($r, $u);
        if ($papel === 'AUTOR') {
            $titulo = $r['clinica_nome'];
            $atendente = nomeDoAtendente($r['veterinario_id']);
            $sub = $atendente ? 'Atendente: ' . $atendente : '';
        } else {
            $titulo = nomeDoUsuario(['tipo' => $r['autor_tipo'], 'id' => (int)$r['autor_id']]) ?: 'Usuário';
            $sub = 'Mensagem para ' . $r['clinica_nome'];
        }
        $res[] = ['id' => (int)$r['id'], 'papel' => $papel, 'status' => $r['status'],
                  'titulo' => $titulo, 'subtitulo' => $sub,
                  'caminho' => '/conversas/' . $r['id'] . '/mensagens',
                  'contraparte' => contraparteDe($r, $papel),
                  'ultima_em' => $r['ultima_em'], 'ultima_mensagem' => ultimaMensagemDe($r['id'])];
    }
    usort($res, function ($x, $y) { return strcmp($y['ultima_em'], $x['ultima_em']); });
    out($res);
}

// veterinário saiu da clínica: passa os atendimentos a outro
function transferirConversas($vetId, $clinicaId) {
    $l = q('SELECT id, status FROM conversa WHERE clinica_id = ? AND veterinario_id = ?', [(int)$clinicaId, (int)$vetId])->fetchAll();
    if (!$l) return;
    $dono = (int)q('SELECT responsavel_id FROM clinica WHERE id = ?', [(int)$clinicaId])->fetchColumn();
    foreach ($l as $c) {
        $novo = $c['status'] === 'ENCERRADA' ? $dono : escolherAtendente($clinicaId);
        q('UPDATE conversa SET veterinario_id = ? WHERE id = ?', [$novo, (int)$c['id']]);
    }
}
