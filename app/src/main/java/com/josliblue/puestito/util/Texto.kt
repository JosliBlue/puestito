package com.josliblue.puestito.util

import java.text.Normalizer

private val MARCAS = "\\p{Mn}+".toRegex()

/** Pasa a minúsculas y quita tildes, para buscar "azucar" y encontrar "Azúcar". */
fun String.paraBuscar(): String =
    Normalizer.normalize(trim().lowercase(), Normalizer.Form.NFD).replace(MARCAS, "")
