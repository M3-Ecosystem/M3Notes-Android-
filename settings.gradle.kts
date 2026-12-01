pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "M3Notes"
include(":app")

// ---------------------------------------------------------------------------
// M3 Design System (https://github.com/M3-Ecosystem/M3DesignSystem), sous-module
// Git épinglé dans third_party/. Il n'est publié sur aucun dépôt Maven : on
// compose donc directement son module :m3-design-system.
//
// Prérequis : `git submodule update --init --recursive`.
// Montée de version : `git -C third_party/M3DesignSystem fetch`, puis
//  `git -C third_party/M3DesignSystem checkout <sha>`, puis commit du pointeur.
//
// Les plugins des modules du DS (AGP, Kotlin, Compose) sont déjà déclarés à la
// racine de ce projet : ils ne sont pas redéclarés ici.
// ---------------------------------------------------------------------------
include(":m3-design-system")
project(":m3-design-system").projectDir = file("third_party/M3DesignSystem/m3-design-system")
