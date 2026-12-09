package com.josliblue.puestito

import android.app.Application
import com.josliblue.puestito.di.AppContainer

/**
 * Clase Application: se crea una sola vez cuando arranca la app.
 * Aquí vive el [AppContainer], que guarda las dependencias compartidas
 * (Firebase, repositorios) para que todos los ViewModels usen las mismas instancias.
 */
class PuestitoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.cloudinaryUploader.iniciar(this)
    }
}
