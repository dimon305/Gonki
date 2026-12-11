package com.tiniminy.blockworld;

import android.content.Context;
import android.opengl.GLSurfaceView;
import java.io.File;

final class GameGLView extends GLSurfaceView {
    private final GameRenderer renderer;
    private volatile float moveX, moveY;
    private volatile boolean breakPressed, placePressed, jumpPressed, paused;
    private boolean jumpConsumed;
    private volatile int quality = 1, selectedSlot;
    private volatile String saveStatus = "Автосохранение включено";
    private float lookX, lookY;
    private volatile String hudInfo = "Загрузка…";

    GameGLView(Context context, File saveFile) {
        super(context);
        setEGLContextClientVersion(3);
        setPreserveEGLContextOnPause(true);
        renderer = new GameRenderer(this, saveFile);
        setRenderer(renderer);
        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }
    void setMovement(float x, float y) { moveX = clamp(x,-1f,1f); moveY = clamp(y,-1f,1f); }
    float getMoveX() { return moveX; }
    float getMoveY() { return moveY; }
    synchronized void addLookDelta(float dx,float dy) { lookX=clamp(lookX+dx,-500f,500f); lookY=clamp(lookY+dy,-500f,500f); }
    synchronized float[] consumeLookDelta() { float[] r={lookX,lookY}; lookX=0; lookY=0; return r; }
    void setBreakPressed(boolean v) { breakPressed=v; }
    void setPlacePressed(boolean v) { placePressed=v; }
    void setJumpPressed(boolean v) { jumpPressed=v; }
    boolean isBreakPressed() { return breakPressed; }
    boolean isPlacePressed() { return placePressed; }
    synchronized boolean consumeJump() {
        if (!jumpPressed) { jumpConsumed=false; return false; }
        if (!jumpConsumed) { jumpConsumed=true; return true; }
        return false;
    }
    void selectSlot(int slot) { selectedSlot=Math.max(0,Math.min(6,slot)); }
    int getSelectedSlot() { return selectedSlot; }
    int getQuality() { return quality; }
    void cycleQuality() { quality=(quality+1)%3; }
    String getQualityName() { return quality==0?"НИЗКАЯ":(quality==1?"СРЕДНЯЯ":"УЛЬТРА"); }
    void togglePause() { paused=!paused; }
    boolean isPaused() { return paused; }
    void requestSave() { queueEvent(renderer::saveWorld); }
    void setSaveStatus(String s) { saveStatus=s; }
    String getSaveStatus() { return saveStatus; }
    String getHudInfo() { return hudInfo; }
    void setHudInfo(String s) { hudInfo=s; }
    private static float clamp(float v,float min,float max) { return Math.max(min,Math.min(max,v)); }
}
