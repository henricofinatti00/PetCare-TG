<?php
// avaliações e denúncias de clínicas

function colunaAutor($u) {
    return $u['tipo'] === 'TUTOR' ? 'tutor_id' : 'veterinario_id';
}

// categorias: chave do app => coluna do banco
function categoriasAvaliacao() {
    return [
        'nota_atendimento'      => 'nota_atendimento',      // Atendimento
        'nota_cuidado'          => 'nota_cuidado',          // Cuidado e bem-estar animal
        'nota_qualidade'        => 'nota_qualidade',        // Qualidade do serviço
        'nota_seguranca'        => 'nota_seguranca',        // Segurança e estrutura
        'nota_precos'           => 'nota_precos',           // Transparência e custos
        'nota_responsabilidade' => 'nota_responsabilidade', // Responsabilidade e confiança
    ];
}

function resumoNotas($chave) {
    $cats = array_keys(categoriasAvaliacao());
    $medias = implode(', ', array_map(function ($c) { return "ROUND(AVG($c), 2) AS $c"; }, $cats));
    $soma = implode(' + ', $cats);
    $r = q("SELECT COUNT(*) AS total, ROUND(AVG(($soma) / 6), 2) AS media, $medias
            FROM avaliacao WHERE clinica_chave = ?", [$chave])->fetch();
    $categorias = [];
    foreach ($cats as $c) $categorias[$c] = (float)($r[$c] ?? 0);
    return ['total' => (int)$r['total'], 'media_nota' => (float)($r['media'] ?? 0), 'categorias' => $categorias];
}

function formatarAvaliacao(array $a, $meuId, $meuTipo) {
    $minha = $meuTipo === 'TUTOR' ? ((int)$a['tutor_id'] === $meuId && $a['tutor_id'] !== null)
                                  : ((int)$a['veterinario_id'] === $meuId && $a['veterinario_id'] !== null);
    $r = [
        'id' => (int)$a['id'], 'autor_nome' => $a['autor_nome'],
        'autor_tipo' => $a['tutor_id'] !== null ? 'TUTOR' : 'VETERINARIO',
        'nota' => (int)$a['nota'],
        'comentario' => $a['comentario'], 'criada_em' => $a['criada_em'], 'atualizada_em' => $a['atualizada_em'],
        'minha' => $minha,
    ];
    foreach (categoriasAvaliacao() as $k => $col) $r[$k] = (int)$a[$col];
    return $r;
}

function listarAvaliacoes($chaveBruta) {
    $u = usuarioAtual();
    $chave = resolverChave($chaveBruta);
    $cols = implode(', ', array_values(categoriasAvaliacao()));
    $l = q("SELECT id, tutor_id, veterinario_id, autor_nome, nota, $cols, comentario, criada_em, atualizada_em
            FROM avaliacao WHERE clinica_chave = ? ORDER BY atualizada_em DESC", [$chave])->fetchAll();
    $av = array_map(function ($a) use ($u) { return formatarAvaliacao($a, $u['id'], $u['tipo']); }, $l);
    $minha = null;
    foreach ($av as $a) if ($a['minha']) $minha = $a;
    out(['chave' => $chave, 'resumo' => resumoNotas($chave), 'avaliacoes' => $av, 'minha' => $minha]);
}

// cria ou atualiza a avaliação (1 por usuário e clínica)
function salvarAvaliacao($chaveBruta) {
    $u = usuarioAtual();
    $chave = resolverChave($chaveBruta);
    $d = body();

    $notas = [];
    foreach (categoriasAvaliacao() as $k => $col) $notas[$col] = inteiro($d, $k, 1, 5);
    $geral  = (int)max(1, min(5, round(array_sum($notas) / count($notas))));
    $coment = texto($d, 'comentario', 1000, false) ?? '';
    $col = colunaAutor($u);

    $cols = array_keys($notas);
    $existente = q("SELECT id FROM avaliacao WHERE clinica_chave = ? AND $col = ?", [$chave, $u['id']])->fetchColumn();
    if ($existente) {
        $set = implode(', ', array_map(function ($c) { return "$c = ?"; }, $cols));
        q("UPDATE avaliacao SET nota = ?, $set, comentario = ? WHERE id = ?",
          array_merge([$geral], array_values($notas), [$coment, $existente]));
        $status = 200;
    } else {
        $marcas = implode(', ', array_fill(0, count($cols), '?'));
        q("INSERT INTO avaliacao (clinica_chave, $col, autor_nome, nota, " . implode(', ', $cols) . ", comentario)
           VALUES (?, ?, ?, ?, $marcas, ?)",
          array_merge([$chave, $u['id'], nomeDoUsuario($u), $geral], array_values($notas), [$coment]));
        $status = 201;
    }
    out(['ok' => true, 'resumo' => resumoNotas($chave)], $status);
}

function excluirMinhaAvaliacao($chaveBruta) {
    $u = usuarioAtual();
    $chave = resolverChave($chaveBruta);
    $col = colunaAutor($u);
    q("DELETE FROM avaliacao WHERE clinica_chave = ? AND $col = ?", [$chave, $u['id']]);
    out(['ok' => true, 'resumo' => resumoNotas($chave)]);
}

function denunciarClinica($chaveBruta) {
    $u = usuarioAtual();
    $chave = resolverChave($chaveBruta);
    $motivo = texto(body(), 'motivo', 500);
    q('INSERT INTO denuncia (clinica_chave, tutor_id, veterinario_id, motivo) VALUES (?, ?, ?, ?)',
      [$chave, $u['tipo'] === 'TUTOR' ? $u['id'] : null, $u['tipo'] === 'VETERINARIO' ? $u['id'] : null, $motivo]);
    out(['ok' => true], 201);
}
