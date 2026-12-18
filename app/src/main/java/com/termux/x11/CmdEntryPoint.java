package com.termux.x11;

import android.os.ParcelFileDescriptor;
import android.view.Surface;

public class CmdEntryPoint {
    public Runnable onConnectRequested = null;
    public void sendBroadcast() { if (onConnectRequested != null) onConnectRequested.run(); }
    public void sendBroadcastDelayed() { sendBroadcast(); }
    public void setDocumentTag(String tag) {}

    public native boolean start(String[] args);
    public native void windowChanged(Surface surface);
    public native void cursorWindowChanged(Surface surface);
    public native ParcelFileDescriptor getXConnection();
    public native ParcelFileDescriptor getLogcatOutput();
    public native void reportFatalError(String message);
    private static native boolean connected();
}
