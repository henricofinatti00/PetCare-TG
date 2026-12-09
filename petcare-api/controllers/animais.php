<?php
// Pets do tutor logado

const PORTES = ['Pequeno', 'Médio', 'Grande'];

function animalDoBody(array $d) {
    $porte = texto($d, 'porte', 20);
    if (!in_array($porte, PORTES, true)) fail(422, 'porte deve ser Pequeno, Médio ou Grande');
    return [
        texto($d, 'nome', 80),
        texto($d, 'especie', 40),
        texto($d, 'raca', 80, false),
        inteiro($d, 'idade', 0, 60, 0),
        $porte,
        texto($d, 'descricao', 500, false),
    ];
}

function formatarAnimal(array $a) {
    $a['id'] = (int)$a['id'];
    $a['tutor_id'] = (int)$a['tutor_id'];
    $a['idade'] = (int)$a['idade'];
    return $a;
}

function animalDoTutor($id, $tutorId) {
    $a = q('SELECT id, tutor_id, nome, especie, raca, idade, porte, descricao, foto_uri FROM animal WHERE id = ? AND tutor_id = ?',
           [(int)$id, $tutorId])->fetch();
    if (!$a) fail(404, 'Pet não encontrado');
    return $a;
}

function listarAnimais() {
    $t = exigirTutor();
    $l = q('SELECT id, tutor_id, nome, especie, raca, idade, porte, descricao, foto_uri FROM animal WHERE tutor_id = ? ORDER BY nome', [$t])->fetchAll();
    out(array_map('formatarAnimal', $l));
}

function criarAnimal() {
    $t = exigirTutor();
    $d = body();
    $v = animalDoBody($d);
    $foto = array_key_exists('foto_uri', $d) ? fotoDoBody($d) : null; // foto é opcional
    q('INSERT INTO animal (tutor_id, nome, especie, raca, idade, porte, descricao, foto_uri) VALUES (?, ?, ?, ?, ?, ?, ?, ?)',
      array_merge([$t], $v, [$foto]));
    out(formatarAnimal(animalDoTutor(db()->lastInsertId(), $t)), 201);
}

function atualizarAnimal($id) {
    $t = exigirTutor();
    animalDoTutor($id, $t);
    $d = body();
    $v = animalDoBody($d);
    q('UPDATE animal SET nome = ?, especie = ?, raca = ?, idade = ?, porte = ?, descricao = ? WHERE id = ? AND tutor_id = ?',
      array_merge($v, [(int)$id, $t]));
    if (array_key_exists('foto_uri', $d)) { // "" remove a foto; sem o campo, a foto atual é mantida
        q('UPDATE animal SET foto_uri = ? WHERE id = ? AND tutor_id = ?', [fotoDoBody($d), (int)$id, $t]);
    }
    out(formatarAnimal(animalDoTutor($id, $t)));
}

function excluirAnimal($id) {
    $t = exigirTutor();
    animalDoTutor($id, $t);
    q('DELETE FROM animal WHERE id = ? AND tutor_id = ?', [(int)$id, $t]);
    out(['ok' => true]);
}
