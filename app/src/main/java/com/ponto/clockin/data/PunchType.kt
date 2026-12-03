package com.ponto.clockin.data

enum class PunchType(val label: String) {
    ENTRADA("Entrada"),
    SAIDA("Saída");

    fun opposite(): PunchType = when (this) {
        ENTRADA -> SAIDA
        SAIDA -> ENTRADA
    }

    companion object {
        fun fromString(value: String): PunchType =
            entries.firstOrNull { it.name == value } ?: ENTRADA
    }
}
