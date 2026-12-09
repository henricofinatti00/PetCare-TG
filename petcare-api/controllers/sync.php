<?php
// GET /sync: devolve tudo que o app precisa após o login

function sincronizar() {
    $u = usuarioAtual();

    $res = [
        'clinicas'   => formatarClinicas(q(selectClinica(false) . ' ORDER BY c.id')->fetchAll()),
        'animais'    => [],
        'vinculo'    => null,
        'pendentes'  => [],
        'avaliacoes' => [],
    ];

    if ($u['tipo'] === 'TUTOR') {
        $l = q('SELECT id, tutor_id, nome, especie, raca, idade, porte, descricao, foto_uri FROM animal WHERE tutor_id = ? ORDER BY id', [$u['id']])->fetchAll();
        $res['animais'] = array_map('formatarAnimal', $l);
    } else {
        $res['vinculo']   = vinculoDoVet($u['id']);
        $res['pendentes'] = pendentesDoResponsavel($u['id']);
    }

    $av = q('SELECT clinica_chave, tutor_id, veterinario_id, autor_nome, nota, nota_precos, nota_atendimento, nota_cuidado, nota_qualidade,
                    nota_seguranca, nota_responsabilidade, comentario
             FROM avaliacao ORDER BY atualizada_em')->fetchAll();
    foreach ($av as $a) {
        $res['avaliacoes'][] = [
            'clinica_chave' => $a['clinica_chave'],
            'autor_tipo'    => $a['tutor_id'] !== null ? 'TUTOR' : 'VETERINARIO',
            'autor_id'      => (int)($a['tutor_id'] !== null ? $a['tutor_id'] : $a['veterinario_id']),
            'autor_nome'    => $a['autor_nome'],
            'nota'          => (int)$a['nota'],
            'nota_precos'   => (int)$a['nota_precos'],
            'nota_atendimento'      => (int)$a['nota_atendimento'],
            'nota_cuidado'          => (int)$a['nota_cuidado'],
            'nota_qualidade'        => (int)$a['nota_qualidade'],
            'nota_seguranca'        => (int)$a['nota_seguranca'],
            'nota_responsabilidade' => (int)$a['nota_responsabilidade'],
            'comentario'    => $a['comentario'],
        ];
    }

    out($res);
}
