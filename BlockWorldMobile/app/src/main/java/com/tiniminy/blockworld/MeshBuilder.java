package com.tiniminy.blockworld;

final class MeshBuilder {
    private static final float[][][] FACE={
        {{1,0,0},{1,1,0},{1,1,1},{1,0,1}},{{0,0,1},{0,1,1},{0,1,0},{0,0,0}},
        {{0,1,1},{1,1,1},{1,1,0},{0,1,0}},{{0,0,0},{1,0,0},{1,0,1},{0,0,1}},
        {{1,0,1},{1,1,1},{0,1,1},{0,0,1}},{{0,0,0},{0,1,0},{1,1,0},{1,0,0}}
    };
    private static final int[][] NORMAL={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    private static final int[] TRI={0,1,2,0,2,3},DX={1,-1,0,0,0,0},DY={0,0,1,-1,0,0},DZ={0,0,0,0,1,-1};
    static MeshData build(World world,Chunk chunk) {
        FloatList opaque=new FloatList(),water=new FloatList(); int bx=chunk.chunkX*Chunk.SIZE,bz=chunk.chunkZ*Chunk.SIZE;
        for(int y=0;y<Chunk.HEIGHT;y++)for(int z=0;z<Chunk.SIZE;z++)for(int x=0;x<Chunk.SIZE;x++){
            int type=chunk.get(x,y,z); if(type==World.AIR)continue; boolean wet=type==World.WATER;
            FloatList target=wet?water:opaque; float variation=.94f+noise(bx+x,y,bz+z)*.10f;
            for(int f=0;f<6;f++){
                int neighbor=world.getBlock(bx+x+DX[f],y+DY[f],bz+z+DZ[f]);
                boolean visible=wet?neighbor==World.AIR:(neighbor==World.AIR||neighbor==World.WATER);
                if(!wet&&neighbor==type&&(type==World.LEAVES||type==World.GLASS))visible=false;
                if(!visible)continue; float[] color=blockColor(type,f,variation);
                float nx=NORMAL[f][0],ny=NORMAL[f][1],nz=NORMAL[f][2];
                for(int index:TRI){float[] p=FACE[f][index];target.add(bx+x+p[0],y+p[1],bz+z+p[2],nx,ny,nz,color[0],color[1],color[2],color[3]);}
            }
        }
        return new MeshData(opaque.toArray(),water.toArray());
    }
    private static float[] blockColor(int t,int face,float v) {
        float r,g,b,a=1;
        switch(t){
            case World.GRASS: if(face==2){r=.35f;g=.68f;b=.23f;}else{r=.43f;g=.31f;b=.18f;}break;
            case World.DIRT:r=.48f;g=.33f;b=.21f;break;
            case World.STONE:r=.48f;g=.51f;b=.52f;break;
            case World.SAND:r=.79f;g=.72f;b=.48f;break;
            case World.WATER:r=.16f;g=.48f;b=.78f;a=.76f;break;
            case World.WOOD:r=.43f;g=.27f;b=.13f;break;
            case World.LEAVES:r=.23f;g=.52f;b=.20f;a=.96f;break;
            case World.BEDROCK:r=.20f;g=.22f;b=.22f;break;
            case World.GLASS:r=.45f;g=.76f;b=.83f;a=.52f;break;
            default:r=1;g=0;b=1;
        }
        float light=face==2?1f:(face==3?.52f:.78f);
        return new float[]{r*v*light,g*v*light,b*v*light,a};
    }
    private static float noise(int x,int y,int z){int n=x*374761393+y*668265263+z*2147483647;n=(n^(n>>>13))*1274126177;n^=n>>>16;return(n&0xFFFF)/65535f;}
    static final class MeshData{final float[] opaque,water;MeshData(float[] o,float[] w){opaque=o;water=w;}}
    private static final class FloatList{
        private float[] data=new float[4096];private int size;
        void add(float... values){ensure(size+values.length);System.arraycopy(values,0,data,size,values.length);size+=values.length;}
        private void ensure(int required){if(required<=data.length)return;int n=data.length;while(n<required)n*=2;float[] e=new float[n];System.arraycopy(data,0,e,0,size);data=e;}
        float[] toArray(){float[] r=new float[size];System.arraycopy(data,0,r,0,size);return r;}
    }
}
