plugins {
    // AGP déclaré une seule fois, ici : la version de la racine fait foi pour
    // :app comme pour :m3-design-system (sous-module, qui n'en déclare aucune).
    id("com.android.application") version "8.13.0" apply false
    id("com.android.library") version "8.13.0" apply false
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("com.google.gms.google-services") version "4.4.4" apply false
}
