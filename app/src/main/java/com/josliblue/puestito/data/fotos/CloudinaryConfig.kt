package com.josliblue.puestito.data.fotos

/**
 * Datos de tu cuenta de Cloudinary. Los dos son públicos (van dentro de la app),
 * por eso se usa un "upload preset" sin firma (unsigned).
 *
 * NUNCA pongas aquí el API Secret ni el API Key: con ellos cualquiera que
 * descompile la app podría borrar o cambiar todas tus fotos.
 */
object CloudinaryConfig {
    /** Cloudinary → Dashboard → "Cloud name". */
    const val CLOUD_NAME = "dy6iqj605"

    /** Cloudinary → Settings → Upload → Upload presets → el preset Unsigned que creaste.
     *  Déjale vacío el "Asset folder": la app elige la carpeta (puestito/{uid}/productos, etc.). */
    const val UPLOAD_PRESET = "puestito_fotos"

    val configurado: Boolean get() = CLOUD_NAME != "TU_CLOUD_NAME"
}
