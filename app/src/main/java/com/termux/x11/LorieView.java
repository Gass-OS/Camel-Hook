package com.termux.x11;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import java.nio.charset.StandardCharsets;

public class LorieView extends SurfaceView {
    static { System.loadLibrary("Xlorie"); }

    public MainActivity activity = new MainActivity();
    public boolean trackpadMode = true;
    public String resMode = "Native";
    public int x11Width = 1920;
    public int x11Height = 1080;
    private long ptr = 0;
    private float lastX = 0f, lastY = 0f, downX = 0f, downY = 0f;
    private boolean moved = false, leftHeld = false;
    private int maxPointers = 0;
    private long lastTapTime = 0L;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable longPressTask = () -> {
        if (ptr != 0 && !moved && maxPointers == 1 && !leftHeld) {
            leftHeld = true;
            sendMouseEvent(ptr, 0f, 0f, 1, true, true);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    };

    public LorieView(Context ctx) {
        super(ctx);
        ptr = nativeInit();
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void attachFd(int fd) { if (ptr != 0) connect(ptr, fd); }

    public void resizeDisplay(int viewW, int viewH) {
        if (ptr == 0 || viewW <= 0 || viewH <= 0) return;
        int rawW = viewW, rawH = viewH;
        if ("1280x720".equals(resMode)) {
            rawW = 1280; rawH = 720;
        } else if ("1080p".equals(resMode) && viewH > 1080) {
            rawH = 1080; rawW = viewW * 1080 / viewH;
        } else if ("720p".equals(resMode) && viewH > 720) {
            rawH = 720; rawW = viewW * 720 / viewH;
        }
        int targetW = Math.max(640, rawW - (rawW % 8));
        int targetH = Math.max(360, rawH - (rawH % 2));
        x11Width = targetW;
        x11Height = targetH;
        setRendererZoom(ptr, 100);
        setFiltering(ptr, 1);
        setViewport(ptr, 0, 0, viewW, viewH, targetW, targetH, 0);
        sendWindowChange(ptr, targetW, targetH, 60, "CAMEL-OS");
    }

    public boolean fetchCursor(int[] out6) { return ptr != 0 && getCursorState(ptr, out6); }

    public void showKeyboard() {
        requestFocus();
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(this, InputMethodManager.SHOW_FORCED);
    }

    public void destroyNative() {
        uiHandler.removeCallbacks(longPressTask);
        if (ptr != 0) { nativeDestroy(ptr); ptr = 0; }
    }

    @Override public boolean onCheckIsTextEditor() { return true; }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        outAttrs.inputType = EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_NONE;
        return new BaseInputConnection(this, false) {
            @Override public boolean commitText(CharSequence text, int newCursorPosition) {
                if (ptr != 0 && text != null && text.length() > 0) {
                    LorieView.this.sendTextEvent(ptr, text.toString().getBytes(StandardCharsets.UTF_8));
                }
                return true;
            }
            @Override public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                if (ptr != 0 && beforeLength > 0) {
                    for (int i = 0; i < beforeLength; i++) {
                        LorieView.this.sendKeyEvent(ptr, 0, KeyEvent.KEYCODE_DEL, true);
                        LorieView.this.sendKeyEvent(ptr, 0, KeyEvent.KEYCODE_DEL, false);
                    }
                }
                return true;
            }
            @Override public boolean sendKeyEvent(KeyEvent event) {
                return LorieView.this.dispatchKeyEvent(event);
            }
        };
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (ptr == 0 || keyCode == KeyEvent.KEYCODE_BACK) return false;
        if (event.getUnicodeChar() != 0 && !event.isCtrlPressed() && !event.isAltPressed()
                && keyCode != KeyEvent.KEYCODE_ENTER && keyCode != KeyEvent.KEYCODE_DEL
                && keyCode != KeyEvent.KEYCODE_TAB && keyCode != KeyEvent.KEYCODE_SPACE) {
            sendTextEvent(ptr, String.valueOf((char) event.getUnicodeChar()).getBytes(StandardCharsets.UTF_8));
            return true;
        }
        return sendKeyEvent(ptr, event.getScanCode(), keyCode, true);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (ptr == 0 || keyCode == KeyEvent.KEYCODE_BACK) return false;
        return sendKeyEvent(ptr, event.getScanCode(), keyCode, false);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (ptr == 0) return false;
        int act = e.getActionMasked();
        if (!trackpadMode) {
            float sx = getWidth() > 0 ? e.getX() * x11Width / getWidth() : e.getX();
            float sy = getHeight() > 0 ? e.getY() * x11Height / getHeight() : e.getY();
            if (act == MotionEvent.ACTION_DOWN) sendMouseEvent(ptr, sx, sy, 1, true, false);
            else if (act == MotionEvent.ACTION_MOVE) sendMouseEvent(ptr, sx, sy, 0, false, false);
            else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) sendMouseEvent(ptr, sx, sy, 1, false, false);
            return true;
        }
        switch (act) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX(); lastY = e.getY(); downX = lastX; downY = lastY;
                moved = false; maxPointers = 1;
                if (System.currentTimeMillis() - lastTapTime < 260) {
                    leftHeld = true;
                    sendMouseEvent(ptr, 0f, 0f, 1, true, true);
                } else {
                    leftHeld = false;
                    uiHandler.postDelayed(longPressTask, 380);
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                maxPointers = Math.max(maxPointers, e.getPointerCount());
                uiHandler.removeCallbacks(longPressTask);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - lastX, dy = e.getY() - lastY;
                lastX = e.getX(); lastY = e.getY();
                if (Math.hypot(lastX - downX, lastY - downY) > 12.0) {
                    moved = true;
                    uiHandler.removeCallbacks(longPressTask);
                }
                if (e.getPointerCount() >= 2) {
                    sendMouseEvent(ptr, -dx * 1.4f, -dy * 1.4f, 4, false, true);
                } else {
                    float scale = getWidth() > 0 ? (float) x11Width / getWidth() : 1f;
                    sendMouseEvent(ptr, dx * scale * 1.15f, dy * scale * 1.15f, 0, false, true);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                uiHandler.removeCallbacks(longPressTask);
                if (leftHeld) {
                    sendMouseEvent(ptr, 0f, 0f, 1, false, true);
                    leftHeld = false;
                } else if (!moved && act == MotionEvent.ACTION_UP) {
                    int btn = maxPointers >= 2 ? 3 : 1;
                    sendMouseEvent(ptr, 0f, 0f, btn, true, true);
                    sendMouseEvent(ptr, 0f, 0f, btn, false, true);
                    if (btn == 1) lastTapTime = System.currentTimeMillis();
                }
                break;
        }
        return true;
    }

    public void injectAndroidKey(int androidKeyCode, boolean down) {
        if (ptr != 0 && androidKeyCode > 0) sendKeyEvent(ptr, 0, androidKeyCode, down);
    }
    public void injectMouseBtn(int btn, boolean down) {
        if (ptr != 0) sendMouseEvent(ptr, 0f, 0f, btn, down, true);
    }
    public void injectMouseDelta(float dx, float dy) {
        if (ptr != 0) sendMouseEvent(ptr, dx, dy, 0, false, true);
    }

    public void resetIme() {}
    public void setRendererViewport(int x, int y, int w, int h, float a, float b, float c, float d) {}
    public void setClipboardText(String text) {}
    public void requestClipboard() {}
    public void onSyncReply(int serial) {}

    private native long nativeInit();
    private native void nativeDestroy(long ptr);
    private native void setViewport(long ptr, int x, int y, int w, int h, int ew, int eh, int hidden);
    private native void setRendererZoom(long ptr, int percent);
    private native void setZoomAnchor(long ptr, float sx, float sy, float fx, float fy);
    private native void clearZoomAnchor(long ptr);
    private native void setFollowCursorPan(long ptr, boolean enabled);
    private native long getCursorPosition(long ptr);
    private native void sendSync(long ptr, int serial);
    private native void setFiltering(long ptr, int filtering);
    private static native void connect(long ptr, int fd);
    private static native boolean connected(long ptr);
    private static native void startLogcat(long ptr, int fd);
    private native void setClipboardSyncEnabled(long ptr, boolean en, boolean ig);
    private native void sendClipboardAnnounce(long ptr);
    private native void sendClipboardEvent(long ptr, byte[] text);
    private native void sendWindowChange(long ptr, int w, int h, int fps, String name);
    private native void sendMouseEvent(long ptr, float x, float y, int btn, boolean down, boolean rel);
    private native void sendTouchEvent(long ptr, int action, int id, int x, int y);
    private native void sendStylusEvent(long ptr, float x, float y, int p, int tx, int ty, int o, int b, boolean er, boolean m);
    private native void requestStylusEnabled(long ptr, boolean enabled);
    private native void sendLockKeysState(long ptr, int state);
    private native boolean sendKeyEvent(long ptr, int scanCode, int keyCode, boolean down);
    private native void sendTextEvent(long ptr, byte[] text);
    private static native boolean requestConnection(long ptr);
    public static native long getLastInputTimestamp();
    public static native void markUserActivity();
    private native boolean getCursorState(long ptr, int[] out);

    static class CriticalNativeProbe { static native boolean probe(long value); }
}
