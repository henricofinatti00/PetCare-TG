<?php
// PetCare API: ponto de entrada e rotas

require __DIR__ . '/core.php';
foreach (['auth', 'animais', 'clinicas', 'vinculos', 'avaliacoes', 'sync', 'chat', 'perfis'] as $c) {
    require __DIR__ . "/controllers/$c.php";
}

$rotas = [];
function rota($metodo, $padrao, $funcao) {
    global $rotas;
    $rotas[] = [$metodo, '#^' . preg_replace('#\{[a-z]+\}#', '([^/]+)', $padrao) . '$#', $funcao];
}

// Rotas (as mais específicas vêm antes das com {parâmetro})
rota('GET',    '/',                           function () { out(['api' => 'PetCare', 'status' => 'ok', 'hora' => date('c')]); });
rota('GET',    '/health',                     function () { db(); out(['status' => 'ok']); });

rota('POST',   '/auth/cadastro/tutor',        'cadastrarTutor');
rota('POST',   '/auth/cadastro/veterinario',  'cadastrarVet');
rota('POST',   '/auth/login',                 'login');
rota('POST',   '/auth/logout',                'logout');
rota('DELETE', '/auth/logout',                'logout');

rota('GET',    '/sync',                       'sincronizar');
rota('GET',    '/me',                         'me');
rota('PUT',    '/me',                         'atualizarPerfil');

rota('GET',    '/animais',                    'listarAnimais');
rota('POST',   '/animais',                    'criarAnimal');
rota('PUT',    '/animais/{id}',               'atualizarAnimal');
rota('DELETE', '/animais/{id}',               'excluirAnimal');

rota('GET',    '/clinicas',                   'listarClinicas');
rota('POST',   '/clinicas',                   'criarClinica');
rota('GET',    '/clinicas/minhas',            'minhasClinicas');
rota('GET',    '/clinicas/{id}',              'verClinica');
rota('PUT',    '/clinicas/{id}',              'atualizarClinica');
rota('DELETE', '/clinicas/{id}',              'excluirClinica');

rota('GET',    '/clinicas/{chave}/avaliacoes',  'listarAvaliacoes');
rota('POST',   '/clinicas/{chave}/avaliacoes',  'salvarAvaliacao');
rota('PUT',    '/clinicas/{chave}/avaliacoes',  'salvarAvaliacao');
rota('DELETE', '/clinicas/{chave}/avaliacoes',  'excluirMinhaAvaliacao');
rota('POST',   '/clinicas/{chave}/denuncias',   'denunciarClinica');


rota('GET',    '/perfis/{tipo}/{id}',         'resumoDoPerfil');
rota('GET',    '/perfis/{tipo}/{id}/foto',    'fotoDoPerfil');
rota('GET',    '/conversas',                  'listarConversas');
rota('GET',    '/conversas/{id}/mensagens',   'mensagensDaConversa');
rota('POST',   '/conversas/{id}/mensagens',   'responderConversa');
rota('GET',    '/conversas/{id}/animais',     'animaisDoAtendimento');
rota('POST',   '/conversas/{id}/encerrar',    'encerrarConversa');
rota('POST',   '/conversas/{id}/reabrir',     'reabrirConversa');
rota('GET',    '/clinicas/{chave}/mensagens', 'minhasMensagensComClinica');
rota('POST',   '/clinicas/{chave}/mensagens', 'enviarMensagemClinica');

rota('GET',    '/vinculos/meu',               'meuVinculo');
rota('DELETE', '/vinculos/meu',               'removerMeuVinculo');
rota('GET',    '/vinculos/pendentes',         'vinculosPendentes');
rota('POST',   '/vinculos',                   'solicitarVinculo');
rota('POST',   '/vinculos/{id}/aprovar',      'aprovarVinculo');
rota('POST',   '/vinculos/{id}/recusar',      'recusarVinculo');
rota('GET',    '/clinicas/{id}/integrantes',  'integrantesDaClinica');
rota('DELETE', '/clinicas/{id}/integrantes/{vetid}', 'desvincularIntegrante');

// descobre o caminho pedido
function caminhoPedido() {
    // não usar parse_url (falha em /clinicas/app:1/...)
    $uri = $_SERVER['REQUEST_URI'] ?? '/';
    $q = strpos($uri, '?');
    if ($q !== false) $uri = substr($uri, 0, $q);
    // usa a pasta do script só se for o index.php
    $script = str_replace('\\', '/', $_SERVER['SCRIPT_NAME'] ?? '');
    $base = basename($script) === 'index.php' ? rtrim(dirname($script), '/') : '';
    if ($base !== '' && strpos($uri, $base) === 0) $uri = substr($uri, strlen($base));
    if (strpos($uri, '/index.php') === 0) $uri = substr($uri, strlen('/index.php'));
    $uri = '/' . trim($uri, '/');
    return $uri;
}

try {
    $metodo = $_SERVER['REQUEST_METHOD'] ?? 'GET';
    $caminho = caminhoPedido();
    $achouCaminho = false;

    foreach ($rotas as $r) {
        if (preg_match($r[1], $caminho, $m)) {
            $achouCaminho = true;
            if ($r[0] === $metodo) {
                array_shift($m);
                call_user_func_array($r[2], $m);
                exit;
            }
        }
    }
    fail($achouCaminho ? 405 : 404, $achouCaminho ? 'Método não permitido' : 'Rota não encontrada');
} catch (ApiError $e) {
    out(['erro' => $e->getMessage()], $e->status);
} catch (PDOException $e) {
    $msg = cfg('debug') ? 'Erro no banco: ' . $e->getMessage() : 'Erro interno no banco de dados';
    out(['erro' => $msg], 500);
} catch (Throwable $e) {
    $msg = cfg('debug') ? 'Erro interno: ' . $e->getMessage() : 'Erro interno do servidor';
    out(['erro' => $msg], 500);
}
