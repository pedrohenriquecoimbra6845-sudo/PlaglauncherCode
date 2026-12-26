/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.tokito

/**
 * What changed in each version, for the animation that is shown the first time the launcher opens after an update
 * ("Launcher atualizado para ..."). The lines are short on purpose: they are drawn in small cards over the home screen.
 * Add one entry for every new version; a version without an entry shows only the title of the update.
 */
object PlagChangelog {
    class Entry(
        val added: List<String> = emptyList(),
        val resolved: List<String> = emptyList(),
        val removed: List<String> = emptyList(),
        val fixed: List<String> = emptyList()
    )

    /** The entry of the version [versionName] (the name that the app has, like "r0.2.6-New-Year"), or null when there is none */
    fun forVersion(versionName: String): Entry? = entries.firstOrNull { versionName.startsWith(it.first) }?.second

    private val entries: List<Pair<String, Entry>> = listOf(
        "r0.2.6" to Entry(
            added = listOf(
                "Tela de Bem-vindo nova, com o personagem acenando",
                "Tubos de lava nos downloads, com o progresso real",
                "Login da Microsoft numa janela do app, com o código já preenchido",
                "Modo Verão e otimização de gravação e live"
            ),
            resolved = listOf(
                "Chunks travando: o Anti-travadas fica sempre no máximo",
                "Câmera mais suave ao mexer o dedo na tela"
            ),
            removed = listOf(
                "A animação antiga de Bem-vindo e a tela \"WELCOME!\"",
                "A opção do Anti-travadas (agora é sempre ligado)"
            ),
            fixed = listOf(
                "O ícone do app aparece certinho, com o P no meio",
                "A barra de progresso dos downloads enche de verdade"
            )
        )
    )
}
