package com.example.petcare.util;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

// utilitários de CPF
public final class CpfUtils {

    private CpfUtils() {
    }

    // remove pontos, traços e espaços
    public static String somenteDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }

    // Formata para 000.000.000-00 (aceita entrada parcial)
    public static String formatar(String texto) {
        String d = somenteDigitos(texto);
        if (d.length() > 11) d = d.substring(0, 11);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length(); i++) {
            if (i == 3 || i == 6) sb.append('.');
            if (i == 9) sb.append('-');
            sb.append(d.charAt(i));
        }
        return sb.toString();
    }

    // Valida o CPF pelos dois dígitos verificadores
    public static boolean isValido(String texto) {
        String cpf = somenteDigitos(texto);
        if (cpf.length() != 11) return false;

        // Rejeita sequências repetidas (111.111.111-11 etc.)
        boolean todosIguais = true;
        for (int i = 1; i < 11; i++) {
            if (cpf.charAt(i) != cpf.charAt(0)) {
                todosIguais = false;
                break;
            }
        }
        if (todosIguais) return false;

        return calcularDigito(cpf, 9) == (cpf.charAt(9) - '0')
                && calcularDigito(cpf, 10) == (cpf.charAt(10) - '0');
    }

    private static int calcularDigito(String cpf, int quantidade) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += (cpf.charAt(i) - '0') * (quantidade + 1 - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }

    // aplica a máscara ao digitar
    public static void aplicarMascara(final EditText campo) {
        campo.addTextChangedListener(new TextWatcher() {
            private boolean editando;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (editando) return;
                editando = true;
                String formatado = formatar(s.toString());
                campo.setText(formatado);
                campo.setSelection(formatado.length());
                editando = false;
            }
        });
    }
}
