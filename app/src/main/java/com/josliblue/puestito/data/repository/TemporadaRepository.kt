package com.josliblue.puestito.data.repository

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.josliblue.puestito.data.CierreTemporada
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.model.Estado
import com.josliblue.puestito.data.model.ResumenSeccion
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.observarDocumento
import com.josliblue.puestito.data.observarLista
import com.josliblue.puestito.util.Dinero
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Temporadas y secciones (semanas).
 * Regla: solo una temporada y una semana abiertas a la vez. La pantalla solo ofrece
 * "abrir" cuando no hay ninguna abierta; las escrituras usan WriteBatch, así funcionan sin internet.
 */
class TemporadaRepository(
    private val firestore: FirebaseFirestore,
    private val rutas: () -> FirestorePaths,
) {

    /** La temporada abierta, o null. */
    fun observarTemporadaAbierta(): Flow<Temporada?> =
        observarLista(Temporada::class.java) {
            rutas().temporadas().whereEqualTo("estado", Estado.ABIERTA.name)
        }.map { it.maxByOrNull { t -> t.fechaInicio?.seconds ?: Long.MAX_VALUE } }

    /** Una temporada por id (para el reporte de una temporada cerrada). */
    fun observarTemporada(id: String): Flow<Temporada?> =
        observarDocumento(Temporada::class.java) { rutas().temporadas().document(id) }

    /** Temporadas cerradas, de la más nueva a la más vieja (orden aquí: sin índice compuesto). */
    fun observarCerradas(): Flow<List<Temporada>> =
        observarLista(Temporada::class.java) {
            rutas().temporadas().whereEqualTo("estado", Estado.CERRADA.name)
        }.map { lista -> lista.sortedByDescending { it.fechaInicio?.seconds ?: 0L } }

    /** Termina la temporada y guarda su cierre. */
    fun cerrarTemporada(temporadaId: String, cierre: CierreTemporada): Task<Void> =
        rutas().temporadas().document(temporadaId).set(
            mapOf(
                "estado" to Estado.CERRADA.name,
                "fechaFin" to FieldValue.serverTimestamp(),
                "fondoFinal" to cierre.fondoFinal,
                "ahorros" to cierre.ahorros,
                "inventarioFinal" to cierre.inventarioFinal,
                "ganancia" to cierre.ganancia,
            ),
            SetOptions.merge(),
        )

    /** La semana abierta, o null. */
    fun observarSeccionAbierta(): Flow<Seccion?> =
        observarLista(Seccion::class.java) {
            rutas().secciones().whereEqualTo("estado", Estado.ABIERTA.name)
        }.map { it.maxByOrNull { s -> s.numero } }

    /**
     * Todas las semanas de una temporada, de la más nueva a la más vieja.
     * Se ordena aquí para no necesitar un índice compuesto en Firestore.
     */
    fun observarSecciones(temporadaId: String): Flow<List<Seccion>> =
        observarLista(Seccion::class.java) {
            rutas().secciones().whereEqualTo("temporadaID", temporadaId)
        }.map { lista -> lista.sortedByDescending { it.numero } }

    /** Abre una temporada y, en la misma escritura, su semana 1 con el mismo fondo e inventario. */
    fun abrirTemporada(fondoInicial: Double, inventarioInicial: Double): Task<Void> {
        val temporadaRef = rutas().temporadas().document()
        val seccionRef = rutas().secciones().document()
        val fondo = Dinero.redondear(fondoInicial)
        val inventario = Dinero.redondear(inventarioInicial)
        return firestore.batch()
            .set(temporadaRef, Temporada(fondoInicial = fondo, inventarioInicial = inventario))
            .set(
                seccionRef,
                Seccion(
                    temporadaID = temporadaRef.id,
                    numero = 1,
                    fondoInicial = fondo,
                    inventarioInicial = inventario,
                )
            )
            .commit()
    }

    /** Abre una semana nueva dentro de la temporada. */
    fun abrirSeccion(temporadaId: String, numero: Int, fondoInicial: Double, inventarioInicial: Double): Task<Void> =
        rutas().secciones().document().set(
            Seccion(
                temporadaID = temporadaId,
                numero = numero,
                fondoInicial = Dinero.redondear(fondoInicial),
                inventarioInicial = Dinero.redondear(inventarioInicial),
            )
        )

    /** Cierra la semana y guarda su resumen. */
    fun cerrarSeccion(seccionId: String, resumen: ResumenSeccion): Task<Void> =
        rutas().secciones().document(seccionId).set(
            mapOf(
                "estado" to Estado.CERRADA.name,
                "fechaFin" to FieldValue.serverTimestamp(),
                "resumen" to resumen.aMapa(),
            ),
            SetOptions.merge(),
        )

    private fun ResumenSeccion.aMapa(): Map<String, Any> = mapOf(
        "compras" to compras,
        "efectivoSobrante" to efectivoSobrante,
        "ventas" to ventas,
        "efectivoFinal" to efectivoFinal,
        "efectivoContado" to efectivoContado,
        "ahorros" to ahorros,
        "inventarioFinal" to inventarioFinal,
        "ganancia" to ganancia,
        "flujoCajaNeto" to flujoCajaNeto,
    )
}
