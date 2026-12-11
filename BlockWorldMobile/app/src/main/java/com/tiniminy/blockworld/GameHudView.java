package com.tiniminy.blockworld;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

final class GameHudView extends View {
    private final GameGLView game;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int movePointer=-1, lookPointer=-1, breakPointer=-1, placePointer=-1, jumpPointer=-1;
    private float lastLookX,lastLookY;
    private boolean stickActive;
    private final float density;

    GameHudView(Context context,GameGLView game) {
        super(context); this.game=game; density=getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_HARDWARE,null); setClickable(true);
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); float w=getWidth(),h=getHeight();
        drawTopBar(c,w); drawCrosshair(c,w*.5f,h*.5f); drawJoystick(c,76*density,h-99*density);
        drawHotbar(c,w,h); drawControls(c,w,h); if(game.isPaused()) drawPauseOverlay(c,w,h);
    }
    private void drawTopBar(Canvas c,float w) {
        float l=16*density; rounded(c,l,14*density,l+115*density,68*density,15*density,0xA51A261F);
        paint.setColor(0xFFE6F2DB); paint.setTextSize(13*density); paint.setFakeBoldText(true);
        c.drawText("BLOCKWORLD",l+13*density,36*density,paint); paint.setFakeBoldText(false);
        paint.setTextSize(9.5f*density); paint.setColor(0xFFB7CBB2); c.drawText(game.getHudInfo(),l+13*density,54*density,paint);
        float y=42*density; drawTopButton(c,w-156*density,y,"SAVE",0xC52D4938);
        drawTopButton(c,w-98*density,y,game.isPaused()?"PLAY":"PAUSE",0xC52D4938);
        drawTopButton(c,w-40*density,y,game.getQualityName(),0xC52D4938);
        paint.setTextSize(9*density); paint.setColor(0xFFB9C9B6); paint.setTextAlign(Paint.Align.RIGHT);
        c.drawText(game.getSaveStatus(),w-16*density,78*density,paint); paint.setTextAlign(Paint.Align.LEFT);
    }
    private void drawTopButton(Canvas c,float cx,float cy,String text,int color) {
        float width=Math.max(50*density,(text.length()*6.1f+18)*density);
        rounded(c,cx-width/2,cy-15*density,cx+width/2,cy+15*density,10*density,color);
        paint.setColor(0xFFE7F0E3); paint.setTextSize(9*density); paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER); c.drawText(text,cx,cy+3.5f*density,paint);
        paint.setTextAlign(Paint.Align.LEFT); paint.setFakeBoldText(false);
    }
    private void drawCrosshair(Canvas c,float x,float y) {
        paint.setColor(0xEFFFFFFF); paint.setStrokeWidth(1.7f*density);
        c.drawLine(x-7*density,y,x-2*density,y,paint); c.drawLine(x+2*density,y,x+7*density,y,paint);
        c.drawLine(x,y-7*density,x,y-2*density,paint); c.drawLine(x,y+2*density,x,y+7*density,paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(density); c.drawCircle(x,y,1.5f*density,paint); paint.setStyle(Paint.Style.FILL);
    }
    private void drawJoystick(Canvas c,float x,float y) {
        float r=54*density; paint.setColor(0x55313E36); c.drawCircle(x,y,r,paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.4f*density); paint.setColor(0x8CD5E2D0); c.drawCircle(x,y,r,paint);
        paint.setStyle(Paint.Style.FILL); float kx=x+game.getMoveX()*r*.62f,ky=y-game.getMoveY()*r*.62f;
        paint.setColor(0xA9E3EEDF); c.drawCircle(kx,ky,20*density,paint); paint.setColor(0x553B5947); c.drawCircle(kx,ky,11*density,paint);
    }
    private void drawHotbar(Canvas c,float w,float h) {
        float slot=34*density,gap=4*density,total=7*slot+6*gap,x=(w-total)*.5f,y=h-45*density;
        int[] colors={0xFF65A83F,0xFF8A6442,0xFF888E92,0xFF9B7041,0xFF4E9349,0xFFD4C184,0xFF88C8D7};
        String[] names={"G","D","S","W","L","A","GL"};
        for(int i=0;i<7;i++) {
            float sx=x+i*(slot+gap); boolean selected=game.getSelectedSlot()==i;
            rounded(c,sx,y,sx+slot,y+slot,7*density,selected?0xE5E8F0D8:0xA51B2820);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth((selected?2.2f:1f)*density);
            paint.setColor(selected?0xFFF0F7D8:0x668DAB91);
            c.drawRoundRect(new RectF(sx+1,y+1,sx+slot-1,y+slot-1),7*density,7*density,paint); paint.setStyle(Paint.Style.FILL);
            float size=17*density; rounded(c,sx+(slot-size)/2,y+5*density,sx+(slot+size)/2,y+22*density,3*density,colors[i]);
            paint.setColor(selected?0xFF243323:0xFFE1EADF); paint.setTextSize(8*density); paint.setFakeBoldText(true);
            paint.setTextAlign(Paint.Align.CENTER); c.drawText(names[i],sx+slot/2,y+33*density,paint); paint.setTextAlign(Paint.Align.LEFT);
        } paint.setFakeBoldText(false);
    }
    private void drawControls(Canvas c,float w,float h) {
        drawAction(c,w-130*density,h-86*density,34*density,"BREAK",0xB53B5142,breakPointer!=-1);
        drawAction(c,w-55*density,h-86*density,34*density,"PLACE",0xB53B5142,placePointer!=-1);
        drawAction(c,w-55*density,h-166*density,34*density,"JUMP",0xB55B754B,jumpPointer!=-1);
    }
    private void drawAction(Canvas c,float x,float y,float r,String label,int color,boolean active) {
        paint.setColor(active?0xDCE4F1D9:color); c.drawCircle(x,y,r,paint); paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.3f*density); paint.setColor(0xA9E4EEE0); c.drawCircle(x,y,r,paint); paint.setStyle(Paint.Style.FILL);
        paint.setColor(active?0xFF223322:0xFFF0F4E9); paint.setTextSize(8.5f*density); paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER); c.drawText(label,x,y+3*density,paint); paint.setTextAlign(Paint.Align.LEFT); paint.setFakeBoldText(false);
    }
    private void drawPauseOverlay(Canvas c,float w,float h) {
        paint.setColor(0x880A100C); c.drawRect(0,0,w,h,paint); float bw=270*density,bh=140*density;
        rounded(c,(w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2,18*density,0xED1B2A21);
        paint.setColor(0xFFF0F5E9); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(22*density); paint.setFakeBoldText(true);
        c.drawText("ПАУЗА",w/2,h/2-12*density,paint); paint.setFakeBoldText(false); paint.setTextSize(11*density);
        paint.setColor(0xFFC0D0BD); c.drawText("Нажми PLAY сверху, чтобы продолжить",w/2,h/2+17*density,paint); paint.setTextAlign(Paint.Align.LEFT);
    }
    private void rounded(Canvas c,float l,float t,float r,float b,float radius,int color) {
        paint.setStyle(Paint.Style.FILL); paint.setColor(color); c.drawRoundRect(new RectF(l,t,r,b),radius,radius,paint);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action=e.getActionMasked(),index=e.getActionIndex();
        switch(action) {
            case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN:
                handlePointerDown(e.getPointerId(index),e.getX(index),e.getY(index)); invalidate(); return true;
            case MotionEvent.ACTION_MOVE:
                for(int i=0;i<e.getPointerCount();i++) {
                    int id=e.getPointerId(i); float x=e.getX(i),y=e.getY(i);
                    if(id==movePointer) updateStick(x,y);
                    else if(id==lookPointer) { game.addLookDelta(x-lastLookX,y-lastLookY); lastLookX=x; lastLookY=y; }
                } invalidate(); return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_POINTER_UP:
                handlePointerUp(e.getPointerId(index)); invalidate(); if(action==MotionEvent.ACTION_UP) performClick(); return true;
            case MotionEvent.ACTION_CANCEL: resetPointers(); invalidate(); return true;
            default:return true;
        }
    }
    private void handlePointerDown(int id,float x,float y) {
        float w=getWidth(),h=getHeight(); if(hitSlot(x,y,w,h)) return;
        if(near(x,y,w-156*density,42*density,35*density)){game.requestSave();return;}
        if(near(x,y,w-98*density,42*density,38*density)){game.togglePause();return;}
        if(near(x,y,w-40*density,42*density,42*density)){game.cycleQuality();return;}
        if(near(x,y,w-130*density,h-86*density,43*density)){breakPointer=id;game.setBreakPressed(true);return;}
        if(near(x,y,w-55*density,h-86*density,43*density)){placePointer=id;game.setPlacePressed(true);return;}
        if(near(x,y,w-55*density,h-166*density,43*density)){jumpPointer=id;game.setJumpPressed(true);return;}
        if(x<w*.40f&&y>h*.48f&&movePointer==-1){movePointer=id;updateStick(x,y);return;}
        if(lookPointer==-1){lookPointer=id;lastLookX=x;lastLookY=y;}
    }
    private boolean hitSlot(float x,float y,float w,float h) {
        float slot=34*density,gap=4*density,total=7*slot+6*gap,start=(w-total)*.5f,top=h-45*density;
        if(y<top||y>top+slot)return false;
        for(int i=0;i<7;i++){float left=start+i*(slot+gap);if(x>=left&&x<=left+slot){game.selectSlot(i);return true;}}
        return false;
    }
    private void updateStick(float x,float y) {
        float cx=76*density,cy=getHeight()-99*density,r=54*density,dx=x-cx,dy=cy-y;
        float len=(float)Math.sqrt(dx*dx+dy*dy); if(len>r){dx*=r/len;dy*=r/len;}
        float mx=dx/r,my=dy/r;if(Math.abs(mx)<.12f)mx=0;if(Math.abs(my)<.12f)my=0;game.setMovement(mx,my);
    }
    private void handlePointerUp(int id) {
        if(id==movePointer){movePointer=-1;game.setMovement(0,0);}
        if(id==lookPointer)lookPointer=-1;
        if(id==breakPointer){breakPointer=-1;game.setBreakPressed(false);}
        if(id==placePointer){placePointer=-1;game.setPlacePressed(false);}
        if(id==jumpPointer){jumpPointer=-1;game.setJumpPressed(false);}
    }
    private void resetPointers() {
        movePointer=lookPointer=breakPointer=placePointer=jumpPointer=-1;game.setMovement(0,0);
        game.setBreakPressed(false);game.setPlacePressed(false);game.setJumpPressed(false);
    }
    private static boolean near(float x,float y,float cx,float cy,float r){float dx=x-cx,dy=y-cy;return dx*dx+dy*dy<=r*r;}
    @Override public boolean performClick(){super.performClick();return true;}
}
