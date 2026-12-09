<?php
// Clínicas: listar (com distância), cadastrar, editar, excluir

const NOMES_DIAS = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'];

// Horário: mesma lógica do HorarioUtils.montar() do app
function descreverDias(array $dias) {
    $marcados = count(array_filter($dias));
    if ($marcados === 0) return '';
    if ($marcados === 7) return 'Todos os dias';

    $partes = [];
    $i = 0;
    while ($i < 7) {
        if (!$dias[$i]) { $i++; continue; }
        $j = $i;
        while ($j + 1 < 7 && $dias[$j + 1]) $j++;
        if ($j - $i + 1 >= 3) {
            $partes[] = NOMES_DIAS[$i] . '-' . NOMES_DIAS[$j];
        } else {
            for ($k = $i; $k <= $j; $k++) $partes[] = NOMES_DIAS[$k];
        }
        $i = $j + 1;
    }
    return implode(', ', $partes);
}

function montarHorario($aberto24h, $abertura, $fechamento, array $dias) {
    $diasTxt = descreverDias($dias);
    if ($diasTxt === '') return '';
    if ($aberto24h) return $diasTxt . ' 24 horas';
    if (!$abertura || !$fechamento) return '';
    return $diasTxt . ' ' . $abertura . '-' . $fechamento;
}

function horaValida($h, $campo) {
    if ($h === null || $h === '') return null;
    if (!preg_match('/^([01]\d|2[0-3]):[0-5]\d$/', (string)$h)) fail(422, "Campo '$campo' deve estar no formato HH:mm");
    return $h;
}

function diasDoBody($v) {
    if (!is_array($v) || count($v) !== 7) fail(422, "Campo 'dias' deve ser uma lista com 7 valores true/false (Seg ... Dom)");
    return array_map(function ($x) { return filter_var($x, FILTER_VALIDATE_BOOLEAN); }, array_values($v));
}

// Consulta base
function selectClinica($comDistancia) {
    $dist = $comDistancia
        ? ", ROUND(6371 * ACOS(LEAST(1, COS(RADIANS(?)) * COS(RADIANS(c.latitude)) * COS(RADIANS(c.longitude) - RADIANS(?))
             + SIN(RADIANS(?)) * SIN(RADIANS(c.latitude)))), 2) AS distancia_km"
        : '';
    return "SELECT c.id, c.nome, c.endereco, c.numero, c.cep, c.telefone, c.latitude, c.longitude,
                   c.responsavel_id, v.nome AS responsavel_nome,
                   c.horario_funcionamento,
                   TIME_FORMAT(c.hora_abertura, '%H:%i') AS hora_abertura,
                   TIME_FORMAT(c.hora_fechamento, '%H:%i') AS hora_fechamento,
                   c.aberto_24h,
                   (SELECT COUNT(*) FROM avaliacao a WHERE a.clinica_chave = CONCAT('app:', c.id)) AS total_avaliacoes,
                   (SELECT ROUND(AVG(a.nota), 2) FROM avaliacao a WHERE a.clinica_chave = CONCAT('app:', c.id)) AS media_nota,
                   (SELECT ROUND(AVG(NULLIF(a.nota_precos, 0)), 2) FROM avaliacao a WHERE a.clinica_chave = CONCAT('app:', c.id)) AS media_precos,
                   (SELECT ROUND(AVG(NULLIF(a.nota_clareza, 0)), 2) FROM avaliacao a WHERE a.clinica_chave = CONCAT('app:', c.id)) AS media_clareza
                   $dist
            FROM clinica c
            JOIN veterinario v ON v.id = c.responsavel_id";
}

function formatarClinicas(array $linhas) {
    if (!$linhas) return [];
    $ids = array_map(function ($l) { return (int)$l['id']; }, $linhas);
    $in = implode(',', array_fill(0, count($ids), '?'));
    $dias = [];
    foreach (q("SELECT clinica_id, dia_semana FROM clinica_dia_aberto WHERE clinica_id IN ($in)", $ids)->fetchAll() as $d) {
        $dias[(int)$d['clinica_id']][(int)$d['dia_semana']] = true;
    }
    $precos = [];
    foreach (q("SELECT clinica_id, categoria, descricao, valor FROM clinica_preco WHERE clinica_id IN ($in) ORDER BY ordem, id", $ids)->fetchAll() as $p) {
        $precos[(int)$p['clinica_id']][] = ['categoria' => $p['categoria'], 'descricao' => $p['descricao'], 'valor' => (float)$p['valor']];
    }
    $res = [];
    foreach ($linhas as $l) {
        $id = (int)$l['id'];
        $arr = [];
        for ($i = 0; $i < 7; $i++) $arr[] = !empty($dias[$id][$i]);
        $c = [
            'id'                    => $id,
            'chave'                 => 'app:' . $id,
            'nome'                  => $l['nome'],
            'endereco'              => $l['endereco'],
            'numero'                => $l['numero'],
            'cep'                   => $l['cep'],
            'telefone'              => $l['telefone'],
            'latitude'              => (float)$l['latitude'],
            'longitude'             => (float)$l['longitude'],
            'responsavel'           => ['id' => (int)$l['responsavel_id'], 'nome' => $l['responsavel_nome']],
            'horario_funcionamento' => $l['horario_funcionamento'],
            'hora_abertura'         => $l['hora_abertura'],
            'hora_fechamento'       => $l['hora_fechamento'],
            'aberto_24h'            => (bool)$l['aberto_24h'],
            'dias'                  => $arr,
            'precos'                => $precos[$id] ?? [],
            'total_avaliacoes'      => (int)$l['total_avaliacoes'],
            'media_nota'            => (float)($l['media_nota'] ?? 0),
            'media_precos'          => (float)($l['media_precos'] ?? 0),
            'media_clareza'         => (float)($l['media_clareza'] ?? 0),
        ];
        if (array_key_exists('distancia_km', $l)) $c['distancia_km'] = (float)$l['distancia_km'];
        $res[] = $c;
    }
    return $res;
}

function buscarClinica($id) {
    $l = q(selectClinica(false) . ' WHERE c.id = ?', [(int)$id])->fetchAll();
    if (!$l) fail(404, 'Clínica não encontrada');
    return formatarClinicas($l)[0];
}

// Endpoints
function listarClinicas() {
    usuarioAtual();
    $busca = isset($_GET['q']) ? trim((string)$_GET['q']) : '';
    $temPos = isset($_GET['lat'], $_GET['lng']) && is_numeric($_GET['lat']) && is_numeric($_GET['lng']);

    $params = [];
    if ($temPos) {
        $lat = (float)$_GET['lat'];
        $lng = (float)$_GET['lng'];
        $params = [$lat, $lng, $lat];
    }
    $sql = selectClinica($temPos);

    $where = [];
    if ($busca !== '') {
        $where[] = '(c.nome LIKE ? OR c.endereco LIKE ?)';
        $params[] = "%$busca%";
        $params[] = "%$busca%";
    }
    if ($where) $sql .= ' WHERE ' . implode(' AND ', $where);

    if ($temPos) {
        if (isset($_GET['raio_km']) && is_numeric($_GET['raio_km'])) {
            $sql .= ' HAVING distancia_km <= ?';
            $params[] = (float)$_GET['raio_km'];
        }
        $sql .= ' ORDER BY distancia_km ASC, c.nome ASC';
    } else {
        $sql .= ' ORDER BY c.nome ASC';
    }
    out(formatarClinicas(q($sql, $params)->fetchAll()));
}

function minhasClinicas() {
    $v = exigirVet();
    out(formatarClinicas(q(selectClinica(false) . ' WHERE c.responsavel_id = ? ORDER BY c.nome', [$v])->fetchAll()));
}

function verClinica($id) {
    usuarioAtual();
    $c = buscarClinica($id);
    $c['veterinarios'] = array_map(function ($v) {
        $v['id'] = (int)$v['id'];
        return $v;
    }, q("SELECT v.id, v.nome, v.especialidade, v.crmv
          FROM solicitacao_vinculo s JOIN veterinario v ON v.id = s.veterinario_id
          WHERE s.clinica_id = ? AND s.status = 'APROVADA' ORDER BY v.nome", [(int)$id])->fetchAll());
    out($c);
}

function camposClinica(array $d, ?array $atual = null) {
    $nome     = array_key_exists('nome', $d) || !$atual ? texto($d, 'nome', 150) : $atual['nome'];
    $endereco = array_key_exists('endereco', $d) || !$atual ? texto($d, 'endereco', 255) : $atual['endereco'];

    // número do estabelecimento (opcional; "" apaga)
    $numero = $atual ? ($atual['numero'] ?? null) : null;
    if (array_key_exists('numero', $d)) {
        $n = trim((string)$d['numero']);
        if (mb_strlen($n) > 10) fail(422, 'O número do estabelecimento deve ter no máximo 10 caracteres');
        $numero = $n === '' ? null : $n;
    }

    $cep = $atual ? $atual['cep'] : null;
    if (array_key_exists('cep', $d)) {
        $cep = somenteDigitos($d['cep']);
        if ($cep === '') $cep = null;
        elseif (strlen($cep) !== 8) fail(422, 'CEP deve ter 8 dígitos');
    }
    $tel = $atual ? $atual['telefone'] : null;
    if (array_key_exists('telefone', $d)) $tel = texto($d, 'telefone', 20, false);

    $lat = array_key_exists('latitude', $d) ? decimal($d, 'latitude', -90, 90) : ($atual ? $atual['latitude'] : 0.0);
    $lng = array_key_exists('longitude', $d) ? decimal($d, 'longitude', -180, 180) : ($atual ? $atual['longitude'] : 0.0);

    // horário (recalcula o texto quando qualquer parte vier no body)
    $h24  = $atual ? $atual['aberto_24h'] : false;
    $abre = $atual ? $atual['hora_abertura'] : null;
    $fecha = $atual ? $atual['hora_fechamento'] : null;
    $dias = $atual ? $atual['dias'] : array_fill(0, 7, false);

    if (array_key_exists('aberto_24h', $d)) $h24 = filter_var($d['aberto_24h'], FILTER_VALIDATE_BOOLEAN);
    if (array_key_exists('hora_abertura', $d)) $abre = horaValida($d['hora_abertura'], 'hora_abertura');
    if (array_key_exists('hora_fechamento', $d)) $fecha = horaValida($d['hora_fechamento'], 'hora_fechamento');
    if (array_key_exists('dias', $d)) $dias = diasDoBody($d['dias']);
    if ($h24) { $abre = null; $fecha = null; }

    return [
        'nome' => $nome, 'endereco' => $endereco, 'numero' => $numero, 'cep' => $cep, 'telefone' => $tel,
        'latitude' => $lat, 'longitude' => $lng,
        'aberto_24h' => $h24, 'hora_abertura' => $abre, 'hora_fechamento' => $fecha, 'dias' => $dias,
        'horario' => montarHorario($h24, $abre, $fecha, $dias),
        'precos' => array_key_exists('precos', $d) ? precosDoBody($d['precos']) : null,
    ];
}

// Tabela de preços da clínica
const CATEGORIAS = ['CONSULTA', 'EXAMES', 'MEDICAMENTOS', 'CIRURGIA', 'ADICIONAIS'];

function precosDoBody($v) {
    if (!is_array($v)) fail(422, "Campo 'precos' deve ser uma lista");
    if (count($v) > 100) fail(422, 'No máximo 100 serviços na tabela de preços');
    $res = [];
    foreach (array_values($v) as $n => $i) {
        if (!is_array($i)) fail(422, 'Preço ' . ($n + 1) . ' inválido');
        $cat = strtoupper((string)($i['categoria'] ?? ''));
        if (!in_array($cat, CATEGORIAS, true)) fail(422, 'Preço ' . ($n + 1) . ': categoria deve ser ' . implode(', ', CATEGORIAS));
        $res[] = ['categoria' => $cat, 'descricao' => texto($i, 'descricao', 200), 'valor' => decimal($i, 'valor', 0, 99999999)];
    }
    return $res;
}

function gravarPrecos($clinicaId, array $precos) {
    q('DELETE FROM clinica_preco WHERE clinica_id = ?', [$clinicaId]);
    foreach ($precos as $ordem => $p) {
        q('INSERT INTO clinica_preco (clinica_id, categoria, descricao, valor, ordem) VALUES (?, ?, ?, ?, ?)',
          [$clinicaId, $p['categoria'], $p['descricao'], $p['valor'], $ordem]);
    }
}

function gravarDias($clinicaId, array $dias) {
    q('DELETE FROM clinica_dia_aberto WHERE clinica_id = ?', [$clinicaId]);
    foreach ($dias as $i => $aberto) {
        if ($aberto) q('INSERT INTO clinica_dia_aberto (clinica_id, dia_semana) VALUES (?, ?)', [$clinicaId, $i]);
    }
}

function criarClinica() {
    $vet = exigirVet();
    $c = camposClinica(body());

    db()->beginTransaction();
    try {
        q('INSERT INTO clinica (nome, endereco, numero, cep, telefone, latitude, longitude, responsavel_id,
                                horario_funcionamento, hora_abertura, hora_fechamento, aberto_24h)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
          [$c['nome'], $c['endereco'], $c['numero'], $c['cep'], $c['telefone'], $c['latitude'], $c['longitude'], $vet,
           $c['horario'], $c['hora_abertura'], $c['hora_fechamento'], $c['aberto_24h'] ? 1 : 0]);
        $id = (int)db()->lastInsertId();
        gravarDias($id, $c['dias']);
        if ($c['precos'] !== null) gravarPrecos($id, $c['precos']);
        db()->commit();
    } catch (Exception $e) {
        db()->rollBack();
        throw $e;
    }
    out(buscarClinica($id), 201);
}

function exigirResponsavel($clinicaId) {
    $vet = exigirVet();
    $c = buscarClinica($clinicaId);
    if ($c['responsavel']['id'] !== $vet) fail(403, 'Só o veterinário responsável pode alterar esta clínica');
    return $c;
}

function atualizarClinica($id) {
    $atual = exigirResponsavel($id);
    $c = camposClinica(body(), $atual);

    db()->beginTransaction();
    try {
        q('UPDATE clinica SET nome = ?, endereco = ?, numero = ?, cep = ?, telefone = ?, latitude = ?, longitude = ?,
                              horario_funcionamento = ?, hora_abertura = ?, hora_fechamento = ?, aberto_24h = ?
           WHERE id = ?',
          [$c['nome'], $c['endereco'], $c['numero'], $c['cep'], $c['telefone'], $c['latitude'], $c['longitude'],
           $c['horario'], $c['hora_abertura'], $c['hora_fechamento'], $c['aberto_24h'] ? 1 : 0, (int)$id]);
        gravarDias((int)$id, $c['dias']);
        if ($c['precos'] !== null) gravarPrecos((int)$id, $c['precos']);
        db()->commit();
    } catch (Exception $e) {
        db()->rollBack();
        throw $e;
    }
    out(buscarClinica($id));
}

function excluirClinica($id) {
    exigirResponsavel($id);
    $chave = 'app:' . (int)$id;
    db()->beginTransaction();
    try {
        q('DELETE FROM avaliacao WHERE clinica_chave = ?', [$chave]);
        q('DELETE FROM denuncia WHERE clinica_chave = ?', [$chave]);
        q('DELETE FROM clinica WHERE id = ?', [(int)$id]); // vínculos e dias saem em cascata
        db()->commit();
    } catch (Exception $e) {
        db()->rollBack();
        throw $e;
    }
    out(['ok' => true]);
}
