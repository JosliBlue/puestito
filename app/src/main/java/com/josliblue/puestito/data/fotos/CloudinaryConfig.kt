package com.josliblue.puestito.data.fotos

import com.josliblue.puestito.BuildConfig

object CloudinaryConfig {
    val CLOUD_NAME: String = BuildConfig.CLOUDINARY_CLOUD_NAME
    val UPLOAD_PRESET: String = BuildConfig.CLOUDINARY_UPLOAD_PRESET

    val configurado: Boolean get() = CLOUD_NAME.isNotBlank() && UPLOAD_PRESET.isNotBlank()
}