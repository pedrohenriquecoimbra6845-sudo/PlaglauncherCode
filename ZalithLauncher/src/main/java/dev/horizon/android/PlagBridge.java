package dev.horizon.android;

/**
 * Plag Launcher: the files of Minecraft Rust Edition (downloaded from Mojang and prepared on the phone) are installed by the
 * engine library, and Plag's own screen shows the progress. The natives live in libhorizon_android.so (rust-engine/plag.rs).
 */
public final class PlagBridge {
    private PlagBridge() {}

    /** Are the game files already on the phone? */
    public static native boolean nativeReady(String home);

    /** Downloads and prepares the game files and blocks until it ends; an empty answer means it worked. */
    public static native String nativeInstall(String home, String cache);

    /** "stage,done,total" of the installation in progress. */
    public static native String nativeProgress();
}
