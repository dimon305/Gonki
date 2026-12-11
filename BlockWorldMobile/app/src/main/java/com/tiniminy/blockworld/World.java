package com.tiniminy.blockworld;

import java.io.*;
import java.util.*;

final class World {
    static final int AIR=0,GRASS=1,DIRT=2,STONE=3,SAND=4,WATER=5,WOOD=6,LEAVES=7,BEDROCK=8,GLASS=9;
    static final int SEA_LEVEL=13;
    private static final int SAVE_VERSION=1;
    private final long seed;
    private final HashMap<Long,Chunk> chunks=new HashMap<>();
    private final HashMap<BlockPos,Integer> edits=new HashMap<>();
    World(long seed){this.seed=seed;}
    long getSeed(){return seed;}
    void ensureAround(float x,float z,int radius){
        int centerX=Math.floorDiv((int)Math.floor(x),Chunk.SIZE),centerZ=Math.floorDiv((int)Math.floor(z),Chunk.SIZE);
        ArrayList<Chunk> added=new ArrayList<>();
        for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
            int cx=centerX+dx,cz=centerZ+dz;long key=chunkKey(cx,cz);
            if(!chunks.containsKey(key)){Chunk c=generateChunk(cx,cz);chunks.put(key,c);added.add(c);}
        }
        if(!added.isEmpty())for(Chunk c:chunks.values())c.dirty=true;
        Iterator<Map.Entry<Long,Chunk>> it=chunks.entrySet().iterator();
        while(it.hasNext()){Chunk c=it.next().getValue();if(Math.abs(c.chunkX-centerX)>radius+1||Math.abs(c.chunkZ-centerZ)>radius+1){c.releaseGpu();it.remove();}}
    }
    ArrayList<Chunk> getChunks(){return new ArrayList<>(chunks.values());}
    int getBlock(int x,int y,int z){
        if(y<0)return BEDROCK;if(y>=Chunk.HEIGHT)return AIR;
        Chunk c=chunks.get(chunkKey(Math.floorDiv(x,Chunk.SIZE),Math.floorDiv(z,Chunk.SIZE)));
        return c==null?AIR:c.get(Math.floorMod(x,Chunk.SIZE),y,Math.floorMod(z,Chunk.SIZE));
    }
    void setBlock(int x,int y,int z,int type){
        if(y<1||y>=Chunk.HEIGHT)return;int cx=Math.floorDiv(x,Chunk.SIZE),cz=Math.floorDiv(z,Chunk.SIZE);
        Chunk c=chunks.get(chunkKey(cx,cz));if(c==null)return;int old=getBlock(x,y,z);if(old==type)return;
        int generated=c.get(Math.floorMod(x,Chunk.SIZE),y,Math.floorMod(z,Chunk.SIZE));BlockPos p=new BlockPos(x,y,z);
        if(generated==type)edits.remove(p);else edits.put(p,type);
        c.set(Math.floorMod(x,Chunk.SIZE),y,Math.floorMod(z,Chunk.SIZE),type);c.dirty=true;markNeighborDirty(x,z);
    }
    private void markNeighborDirty(int x,int z){
        int lx=Math.floorMod(x,Chunk.SIZE),lz=Math.floorMod(z,Chunk.SIZE),cx=Math.floorDiv(x,Chunk.SIZE),cz=Math.floorDiv(z,Chunk.SIZE);
        if(lx==0)markDirty(cx-1,cz);if(lx==Chunk.SIZE-1)markDirty(cx+1,cz);
        if(lz==0)markDirty(cx,cz-1);if(lz==Chunk.SIZE-1)markDirty(cx,cz+1);
    }
    private void markDirty(int x,int z){Chunk c=chunks.get(chunkKey(x,z));if(c!=null)c.dirty=true;}
    int surfaceHeight(int x,int z){return Math.max(heightAt(x,z),SEA_LEVEL)+1;}
    private int heightAt(int x,int z){
        double broad=Math.sin(x*.035)*2.8+Math.cos(z*.041)*2.5+Math.sin((x+z)*.019)*3.2;
        double detail=Math.sin(x*.13+Math.cos(z*.09))*.8+Math.cos(z*.16-x*.05)*.55;
        return clamp((int)Math.round(14+broad+detail),4,29);
    }
    private Chunk generateChunk(int cx,int cz){
        Chunk c=new Chunk(cx,cz);
        for(int z=0;z<Chunk.SIZE;z++)for(int x=0;x<Chunk.SIZE;x++){
            int wx=cx*Chunk.SIZE+x,wz=cz*Chunk.SIZE+z,top=heightAt(wx,wz);
            for(int y=0;y<=top;y++){
                int type;if(y==0)type=BEDROCK;else if(y==top)type=top<=SEA_LEVEL+1?SAND:GRASS;
                else if(y>=top-3)type=top<=SEA_LEVEL+1?SAND:DIRT;else type=STONE;c.set(x,y,z,type);
            }
            if(top<SEA_LEVEL)for(int y=top+1;y<=SEA_LEVEL;y++)c.set(x,y,z,WATER);
        }
        for(int z=2;z<Chunk.SIZE-2;z++)for(int x=2;x<Chunk.SIZE-2;x++){
            int wx=cx*Chunk.SIZE+x,wz=cz*Chunk.SIZE+z,top=heightAt(wx,wz);long h=hash(wx,wz,seed);
            if(top>SEA_LEVEL+1&&(h&1023L)<13L){
                int trunk=3+(int)((h>>>12)&1L);for(int y=1;y<=trunk;y++)c.set(x,top+y,z,WOOD);int crown=top+trunk;
                for(int dy=-1;dy<=2;dy++){int radius=dy==2?1:2;for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
                    if(Math.abs(dx)==radius&&Math.abs(dz)==radius&&dy<2)continue;
                    int lx=x+dx,lz=z+dz;if(lx>=0&&lx<Chunk.SIZE&&lz>=0&&lz<Chunk.SIZE&&c.get(lx,crown+dy,lz)==AIR)c.set(lx,crown+dy,lz,LEAVES);
                }}
            }
        }
        for(Map.Entry<BlockPos,Integer> e:edits.entrySet()){BlockPos p=e.getKey();if(Math.floorDiv(p.x,Chunk.SIZE)==cx&&Math.floorDiv(p.z,Chunk.SIZE)==cz)c.set(Math.floorMod(p.x,Chunk.SIZE),p.y,Math.floorMod(p.z,Chunk.SIZE),e.getValue());}
        c.dirty=true;return c;
    }
    void save(File file)throws IOException{
        File parent=file.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())throw new IOException("Cannot create save directory");
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))){
            out.writeInt(SAVE_VERSION);out.writeLong(seed);out.writeInt(edits.size());
            for(Map.Entry<BlockPos,Integer> e:edits.entrySet()){BlockPos p=e.getKey();out.writeInt(p.x);out.writeInt(p.y);out.writeInt(p.z);out.writeInt(e.getValue());}
        }
    }
    static World loadOrCreate(File file){
        if(file!=null&&file.isFile())try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            int version=in.readInt();if(version!=SAVE_VERSION)throw new IOException("Unsupported save version");
            World w=new World(in.readLong());int count=in.readInt();if(count<0||count>200000)throw new IOException("Invalid save data");
            for(int i=0;i<count;i++){int x=in.readInt(),y=in.readInt(),z=in.readInt(),type=in.readInt();if(y>=1&&y<Chunk.HEIGHT&&type>=AIR&&type<=GLASS)w.edits.put(new BlockPos(x,y,z),type);}
            return w;
        }catch(Exception ignored){}
        return new World(0xB10C2026L);
    }
    private static long chunkKey(int x,int z){return(((long)x)<<32)^(z&0xffffffffL);}
    private static int clamp(int v,int min,int max){return Math.max(min,Math.min(max,v));}
    private static long hash(int x,int z,long seed){
        long n=seed^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL);n^=n>>>30;n*=0xBF58476D1CE4E5B9L;
        n^=n>>>27;n*=0x94D049BB133111EBL;return n^(n>>>31);
    }
    static final class BlockPos{
        final int x,y,z;BlockPos(int x,int y,int z){this.x=x;this.y=y;this.z=z;}
        @Override public boolean equals(Object o){if(this==o)return true;if(!(o instanceof BlockPos))return false;BlockPos p=(BlockPos)o;return x==p.x&&y==p.y&&z==p.z;}
        @Override public int hashCode(){int r=x;r=31*r+y;return 31*r+z;}
    }
}
