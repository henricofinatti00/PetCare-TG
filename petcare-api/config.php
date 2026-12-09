<?php
// Configuração da API PetCare (XAMPP padrão: root sem senha)
return [
    'db_host'    => '127.0.0.1',
    'db_name'    => 'petcare',
    'db_user'    => 'root',
    'db_pass'    => '',
    'db_charset' => 'utf8mb4',
    'token_dias' => 30,     // validade do login
    'debug'      => true,   // true mostra detalhe de erro 500 (coloque false em produção)
];
