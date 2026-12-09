package com.josliblue.puestito.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/** usuarios/{uid} */
data class Usuario(
    @DocumentId val id: String = "",
    val correo: String = "",
    @ServerTimestamp val fechaRegistro: Timestamp? = null,
)
