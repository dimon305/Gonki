package com.tiniminy.blockworld;

import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.io.File;
import java.nio.*;
import java.util.*;

final class GameRenderer implements GLSurfaceView.Renderer {
    private static final float PLAYER_HEIGHT=1.72f,PLAYER_SPEED=4.35f;
    private static final int[] BLOCKS={World.GRASS,World.DIRT,World.STONE,World.WOOD,World.LEAVES,World.SAND,World.GLASS};
    private final GameGLView host;private final File saveFile;
    private final float[] projection=new float[16],view=new float[16],vp=new float[16],model=new float[16];
    private World world;private int program,uVP,uModel,uTime,uWater,uCameraPos,uFogColor,uFogDensity,uLightDir,uLightPower;
    private int width=1,height=1,loadedQuality=-1;
    private float playerX=8.5f,playerY=18f,playerZ=8.5f,velocityY,yaw,pitch,timeOfDay=.25f,animationTime,nextActionTime,nextAutoSaveTime=30f;
    private long lastFrameNanos,fpsStart;private int fpsFrames;private volatile int renderFps;
    GameRenderer(GameGLView host,File saveFile){this.host=host;this.saveFile=saveFile;}
    @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,javax.microedition.khronos.egl.EGLConfig config){
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);GLES30.glDepthFunc(GLES30.GL_LEQUAL);GLES30.glDisable(GLES30.GL_CULL_FACE);GLES30.glDisable(GLES30.GL_DITHER);
        program=ShaderUtils.createProgram();uVP=GLES30.glGetUniformLocation(program,"uVP");uModel=GLES30.glGetUniformLocation(program,"uModel");
        uTime=GLES30.glGetUniformLocation(program,"uTime");uWater=GLES30.glGetUniformLocation(program,"uWater");
        uCameraPos=GLES30.glGetUniformLocation(program,"uCameraPos");uFogColor=GLES30.glGetUniformLocation(program,"uFogColor");
        uFogDensity=GLES30.glGetUniformLocation(program,"uFogDensity");uLightDir=GLES30.glGetUniformLocation(program,"uLightDir");uLightPower=GLES30.glGetUniformLocation(program,"uLightPower");
        if(world==null){world=World.loadOrCreate(saveFile);playerY=world.surfaceHeight((int)playerX,(int)playerZ);world.ensureAround(playerX,playerZ,radiusForQuality(host.getQuality()));loadedQuality=host.getQuality();}
        else for(Chunk c:world.getChunks()){c.opaqueVbo=0;c.waterVbo=0;c.dirty=true;}
        lastFrameNanos=System.nanoTime();fpsStart=lastFrameNanos;
    }
    @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl,int w,int h){
        width=Math.max(1,w);height=Math.max(1,h);GLES30.glViewport(0,0,width,height);Matrix.perspectiveM(projection,0,72f,(float)width/height,.08f,190f);
    }
    @Override public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl){
        long now=System.nanoTime();float dt=Math.min(.05f,Math.max(.001f,(now-lastFrameNanos)/1_000_000_000f));lastFrameNanos=now;animationTime+=dt;
        fpsFrames++;if(now-fpsStart>=1_000_000_000L){renderFps=fpsFrames;fpsFrames=0;fpsStart=now;}
        if(world!=null){
            if(!host.isPaused())updateWorld(dt);
            if(animationTime>=nextAutoSaveTime){saveWorld();nextAutoSaveTime=animationTime+30f;}
            int q=host.getQuality();if(q!=loadedQuality){world.ensureAround(playerX,playerZ,radiusForQuality(q));loadedQuality=q;}
            world.ensureAround(playerX,playerZ,radiusForQuality(q));uploadDirtyChunks();renderScene();
            host.setHudInfo(String.format(Locale.US,"X%.0f Y%.0f Z%.0f • %dFPS",playerX,playerY,playerZ,renderFps));
        }
    }
    private void updateWorld(float dt){
        timeOfDay=(timeOfDay+dt*.0095f)%1f;float[] look=host.consumeLookDelta();yaw+=look[0]*.0032f;pitch=clamp(pitch-look[1]*.0032f,-1.32f,1.32f);
        float mx=host.getMoveX(),my=host.getMoveY(),fx=(float)Math.sin(yaw),fz=(float)-Math.cos(yaw),sx=(float)Math.cos(yaw),sz=(float)Math.sin(yaw);
        float dx=fx*my+sx*mx,dz=fz*my+sz*mx,len=(float)Math.sqrt(dx*dx+dz*dz);if(len>1){dx/=len;dz/=len;}
        playerX+=dx*PLAYER_SPEED*dt;playerZ+=dz*PLAYER_SPEED*dt;
        int ground=world.surfaceHeight((int)Math.floor(playerX),(int)Math.floor(playerZ));boolean grounded=playerY<=ground+.025f;
        if(host.consumeJump()&&grounded)velocityY=5.3f;velocityY-=13.8f*dt;playerY+=velocityY*dt;
        if(playerY<ground){playerY=ground;velocityY=0;}if(playerY>Chunk.HEIGHT-3){playerY=Chunk.HEIGHT-3;velocityY=0;}
        if(animationTime>=nextActionTime){
            if(host.isBreakPressed()){World.BlockPos hit=raycast(true);if(hit!=null)world.setBlock(hit.x,hit.y,hit.z,World.AIR);nextActionTime=animationTime+.17f;}
            else if(host.isPlacePressed()){World.BlockPos p=raycast(false);if(p!=null&&!isInsidePlayer(p.x,p.y,p.z))world.setBlock(p.x,p.y,p.z,BLOCKS[host.getSelectedSlot()]);nextActionTime=animationTime+.20f;}
        }
    }
    private boolean isInsidePlayer(int x,int y,int z){return Math.abs(x+.5f-playerX)<.75f&&Math.abs(z+.5f-playerZ)<.75f&&y>=playerY&&y<playerY+PLAYER_HEIGHT;}
    private World.BlockPos raycast(boolean returnHit){
        float ex=playerX,ey=playerY+1.58f,ez=playerZ,cp=(float)Math.cos(pitch);
        float dx=(float)Math.sin(yaw)*cp,dy=(float)Math.sin(pitch),dz=(float)-Math.cos(yaw)*cp;
        int lx=Integer.MIN_VALUE,ly=0,lz=0;
        for(float d=.12f;d<=6f;d+=.09f){
            int x=(int)Math.floor(ex+dx*d),y=(int)Math.floor(ey+dy*d),z=(int)Math.floor(ez+dz*d);
            if(x==lx&&y==ly&&z==lz)continue;int type=world.getBlock(x,y,z);
            if(type!=World.AIR){if(returnHit)return new World.BlockPos(x,y,z);return lx!=Integer.MIN_VALUE?new World.BlockPos(lx,ly,lz):null;}
            lx=x;ly=y;lz=z;
        }return null;
    }
    private void uploadDirtyChunks(){
        for(Chunk c:world.getChunks())if(c.dirty){
            MeshBuilder.MeshData data=MeshBuilder.build(world,c);c.releaseGpu();c.opaqueVbo=uploadBuffer(data.opaque);c.waterVbo=uploadBuffer(data.water);
            c.opaqueVertices=data.opaque.length/10;c.waterVertices=data.water.length/10;c.dirty=false;
        }
    }
    private int uploadBuffer(float[] vertices){
        if(vertices.length==0)return 0;int[] id=new int[1];GLES30.glGenBuffers(1,id,0);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,id[0]);
        FloatBuffer b=ByteBuffer.allocateDirect(vertices.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(vertices).position(0);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,vertices.length*4,b,GLES30.GL_STATIC_DRAW);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,0);return id[0];
    }
    private void renderScene(){
        float daylight=(float)Math.max(.08,Math.min(1,Math.sin(timeOfDay*Math.PI*2)*.82+.24)),night=1-daylight;
        float skyR=.055f*night+.46f*daylight,skyG=.075f*night+.70f*daylight,skyB=.14f*night+.92f*daylight;
        GLES30.glClearColor(skyR,skyG,skyB,1);GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT|GLES30.GL_DEPTH_BUFFER_BIT);GLES30.glUseProgram(program);
        float ex=playerX,ey=playerY+PLAYER_HEIGHT-.08f,ez=playerZ,cp=(float)Math.cos(pitch);
        float dx=(float)Math.sin(yaw)*cp,dy=(float)Math.sin(pitch),dz=(float)-Math.cos(yaw)*cp;
        Matrix.setLookAtM(view,0,ex,ey,ez,ex+dx,ey+dy,ez+dz,0,1,0);Matrix.multiplyMM(vp,0,projection,0,view,0);
        GLES30.glUniformMatrix4fv(uVP,1,false,vp,0);GLES30.glUniform1f(uTime,animationTime);GLES30.glUniform3f(uCameraPos,ex,ey,ez);
        GLES30.glUniform3f(uFogColor,skyR,skyG,skyB);float fog=host.getQuality()==0?.022f:(host.getQuality()==1?.012f:.008f);GLES30.glUniform1f(uFogDensity,fog);
        float angle=timeOfDay*(float)Math.PI*2,lx=(float)Math.cos(angle)*.45f,ly=Math.max(.22f,(float)Math.sin(angle)),lz=.48f,ll=(float)Math.sqrt(lx*lx+ly*ly+lz*lz);
        GLES30.glUniform3f(uLightDir,lx/ll,ly/ll,lz/ll);GLES30.glUniform1f(uLightPower,daylight);
        ArrayList<Chunk> chunks=world.getChunks();
        for(Chunk c:chunks)if(c.opaqueVbo!=0&&c.opaqueVertices>0){setModel(c);GLES30.glUniform1f(uWater,0);drawVbo(c.opaqueVbo,c.opaqueVertices);}
        chunks.sort(Comparator.comparingDouble((Chunk c)->distanceSquared(c,playerX,playerZ)).reversed());
        GLES30.glEnable(GLES30.GL_BLEND);GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA,GLES30.GL_ONE_MINUS_SRC_ALPHA);GLES30.glDepthMask(false);GLES30.glUniform1f(uWater,1);
        for(Chunk c:chunks)if(c.waterVbo!=0&&c.waterVertices>0){setModel(c);drawVbo(c.waterVbo,c.waterVertices);}
        GLES30.glDepthMask(true);GLES30.glDisable(GLES30.GL_BLEND);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,0);GLES30.glUseProgram(0);
    }
    private static double distanceSquared(Chunk c,float x,float z){float cx=c.chunkX*Chunk.SIZE+Chunk.SIZE*.5f,cz=c.chunkZ*Chunk.SIZE+Chunk.SIZE*.5f,dx=cx-x,dz=cz-z;return dx*dx+dz*dz;}
    private void setModel(Chunk c){Matrix.setIdentityM(model,0);model[12]=c.chunkX*Chunk.SIZE;model[14]=c.chunkZ*Chunk.SIZE;GLES30.glUniformMatrix4fv(uModel,1,false,model,0);}
    private void drawVbo(int id,int count){
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,id);GLES30.glEnableVertexAttribArray(0);GLES30.glEnableVertexAttribArray(1);GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(0,3,GLES30.GL_FLOAT,false,40,0);GLES30.glVertexAttribPointer(1,3,GLES30.GL_FLOAT,false,40,12);
        GLES30.glVertexAttribPointer(2,4,GLES30.GL_FLOAT,false,40,24);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,count);
    }
    void saveWorld(){if(world==null)return;try{world.save(saveFile);host.setSaveStatus("Мир сохранён");}catch(Exception e){host.setSaveStatus("Ошибка сохранения");}}
    private static int radiusForQuality(int q){return q==0?1:(q==1?2:3);}
    private static float clamp(float v,float min,float max){return Math.max(min,Math.min(max,v));}
}
