package dev.horizon.android;

/** SAF result callback only. The native activity, UI and file operations stay Rust. */
public final class HorizonActivity extends android.app.NativeActivity {
    static { System.loadLibrary("horizon_android"); }
    private native void nativeDocumentResult(int request, int result, String uri);

    // Plag Launcher: Plag's own menu floats over the game (see PlagRustOverlay).
    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        try {
            com.movtery.zalithlauncher.ui.screens.main.PlagRustOverlay.attach(this);
        } catch (Throwable ignored) {
            // the game must start even if the menu cannot
        }
    }

    @Override protected void onDestroy() {
        try {
            com.movtery.zalithlauncher.ui.screens.main.PlagRustOverlay.detach(this);
        } catch (Throwable ignored) {
            // nothing to clean
        }
        super.onDestroy();
    }

    @Override protected void onActivityResult(int request, int result, android.content.Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 4101) return;
        nativeDocumentResult(request, result,
                data == null || data.getData() == null ? null : data.getData().toString());
    }
}
