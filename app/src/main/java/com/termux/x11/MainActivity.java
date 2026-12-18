package com.termux.x11;

public class MainActivity {
    public long lastServerHeartbeat = 0L;
    public Runnable onConnectionChanged = null;

    public void clientConnectedStateChanged() {
        if (onConnectionChanged != null) onConnectionChanged.run();
    }

    private static native void nativeSetLaunchWindowingModeFreeform(Object options);
}
