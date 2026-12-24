/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0.
 */
package com.movtery.zalithlauncher.setting.enums

/** Source used by the in-game FPS indicator. */
enum class FpsCounterMode {
    /** Uses the launcher's existing frame-count sampling implementation. */
    STANDARD,
    /** Uses the Rust EMA counter over the actual Minecraft frame count. */
    RUST
}
