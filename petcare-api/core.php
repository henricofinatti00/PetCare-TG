<?php
// Núcleo: conexão, respostas JSON, validações e autenticação

$CONFIG = require __DIR__ . '/config.php';

header('Content-Type: application/json; charset=utf-8');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Headers: Content-Type, Authorization');
header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') {
    http_response_code(204);
    exit;
}

function cfg($chave) {
    global $CONFIG;
    return $CONFIG[$chave];
}

function db() {
    static $pdo = null;
    if ($pdo === null) {
        $dsn = sprintf('mysql:host=%s;dbname=%s;charset=%s', cfg('db_host'), cfg('db_name'), cfg('db_charset'));
        $pdo = new PDO($dsn, cfg('db_user'), cfg('db_pass'), [
            PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES   => false,
        ]);
    }
    return $pdo;
}

function q($sql, array $params = []) {
    $st = db()->prepare($sql);
    $st->execute($params);
    return $st;
}

// respostas
class ApiError extends Exception {
    public $status;
    public function __construct($status, $mensagem) {
        parent::__construct($mensagem);
        $this->status = $status;
    }
}

function out($dados, $status = 200) {
    http_response_code($status);
    echo json_encode($dados, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_PRESERVE_ZERO_FRACTION);
    exit;
}

function fail($status, $mensagem) {
    throw new ApiError($status, $mensagem);
}

// entrada
function body() {
    static $b = null;
    if ($b === null) {
        $raw = file_get_contents('php://input');
        $b = ($raw === '' || $raw === false) ? [] : json_decode($raw, true);
        if (!is_array($b)) fail(400, 'JSON inválido');
    }
    return $b;
}

function texto(array $d, $k, $max, $obrigatorio = true) {
    $v = $d[$k] ?? null;
    if ($v === null || (is_string($v) && trim($v) === '')) {
        if ($obrigatorio) fail(422, "Campo '$k' é obrigatório");
        return null;
    }
    if (!is_string($v) && !is_numeric($v)) fail(422, "Campo '$k' inválido");
    $v = trim((string)$v);
    if (mb_strlen($v) > $max) fail(422, "Campo '$k' passa de $max caracteres");
    return $v;
}

function inteiro(array $d, $k, $min, $max, $padrao = null) {
    if (!array_key_exists($k, $d) || $d[$k] === null || $d[$k] === '') {
        if ($padrao === null) fail(422, "Campo '$k' é obrigatório");
        return $padrao;
    }
    if (!is_numeric($d[$k]) || (int)$d[$k] != $d[$k]) fail(422, "Campo '$k' deve ser um número inteiro");
    $n = (int)$d[$k];
    if ($n < $min || $n > $max) fail(422, "Campo '$k' deve estar entre $min e $max");
    return $n;
}

function decimal(array $d, $k, $min, $max, $padrao = null) {
    if (!array_key_exists($k, $d) || $d[$k] === null || $d[$k] === '') {
        if ($padrao === null) fail(422, "Campo '$k' é obrigatório");
        return $padrao;
    }
    if (!is_numeric($d[$k])) fail(422, "Campo '$k' deve ser numérico");
    $n = (float)$d[$k];
    if ($n < $min || $n > $max) fail(422, "Campo '$k' deve estar entre $min e $max");
    return $n;
}

function somenteDigitos($s) {
    return preg_replace('/\D/', '', (string)$s);
}

// Mesma regra do CpfUtils.isValido() do app
function cpfValido($cpf) {
    $cpf = somenteDigitos($cpf);
    if (strlen($cpf) !== 11 || preg_match('/^(\d)\1{10}$/', $cpf)) return false;
    foreach ([9, 10] as $n) {
        $soma = 0;
        for ($i = 0; $i < $n; $i++) $soma += (int)$cpf[$i] * ($n + 1 - $i);
        $dig = ($soma * 10) % 11;
        if ($dig === 10) $dig = 0;
        if ($dig !== (int)$cpf[$n]) return false;
    }
    return true;
}

function cpfDoBody(array $d) {
    $cpf = somenteDigitos(texto($d, 'cpf', 20));
    if (!cpfValido($cpf)) fail(422, 'CPF inválido');
    return $cpf;
}

function emailDoBody(array $d, $campo) {
    $e = strtolower(texto($d, $campo, 150));
    if (!filter_var($e, FILTER_VALIDATE_EMAIL)) fail(422, "E-mail inválido em '$campo'");
    return $e;
}

function senhaDoBody(array $d) {
    $s = texto($d, 'senha', 100);
    if (mb_strlen($s) < 6) fail(422, 'A senha deve ter pelo menos 6 caracteres');
    return $s;
}

// autenticação
function criarSessao($tipo, $id) {
    $token = bin2hex(random_bytes(32));
    q('DELETE FROM sessao WHERE expira_em < NOW()');
    q('INSERT INTO sessao (token_hash, tipo, usuario_id, expira_em)
       VALUES (?, ?, ?, DATE_ADD(NOW(), INTERVAL ? DAY))',
      [hash('sha256', $token), $tipo, $id, cfg('token_dias')]);
    return $token;
}

function tokenDaRequisicao() {
    $h = $_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '';
    if ($h === '' && function_exists('getallheaders')) {
        foreach (getallheaders() as $nome => $valor) {
            if (strcasecmp($nome, 'Authorization') === 0) $h = $valor;
        }
    }
    return preg_match('/^Bearer\s+(\S+)$/i', trim($h), $m) ? $m[1] : null;
}

// Devolve ['tipo' => 'TUTOR'|'VETERINARIO', 'id' => int]
function usuarioAtual() {
    static $u = false;
    if ($u === false) {
        $token = tokenDaRequisicao();
        if (!$token) fail(401, 'Faça login para continuar');
        $s = q('SELECT tipo, usuario_id FROM sessao WHERE token_hash = ? AND expira_em > NOW()',
               [hash('sha256', $token)])->fetch();
        if (!$s) fail(401, 'Sessão inválida ou expirada');
        $u = ['tipo' => $s['tipo'], 'id' => (int)$s['usuario_id']];
    }
    return $u;
}

function exigirTutor() {
    $u = usuarioAtual();
    if ($u['tipo'] !== 'TUTOR') fail(403, 'Apenas tutores podem fazer isso');
    return $u['id'];
}

function exigirVet() {
    $u = usuarioAtual();
    if ($u['tipo'] !== 'VETERINARIO') fail(403, 'Apenas veterinários podem fazer isso');
    return $u['id'];
}

function nomeDoUsuario($u) {
    if ($u['tipo'] === 'TUTOR') {
        return q('SELECT nome FROM tutor WHERE id = ?', [$u['id']])->fetchColumn();
    }
    return 'Dr(a). ' . q('SELECT nome FROM veterinario WHERE id = ?', [$u['id']])->fetchColumn();
}

// chave da clínica: app:12, osm:345 ou só 12
function resolverChave($bruta) {
    $c = urldecode($bruta);
    if (ctype_digit($c)) $c = 'app:' . $c;
    if (!preg_match('/^(app|osm):[A-Za-z0-9_\-]{1,50}$/', $c)) fail(400, 'Chave de clínica inválida');
    if (strpos($c, 'app:') === 0) {
        $id = (int)substr($c, 4);
        if (!q('SELECT 1 FROM clinica WHERE id = ?', [$id])->fetchColumn()) fail(404, 'Clínica não encontrada');
    }
    return $c;
}
