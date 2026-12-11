package com.tiniminy.blockworld;

final class Chunk {
    static final int SIZE = 16;
    static final int HEIGHT = 48;
    final int chunkX, chunkZ;
    final int[] blocks = new int[SIZE * HEIGHT * SIZE];
    boolean dirty = true;
    int opaqueVbo, waterVbo, opaqueVertices, waterVertices;

    Chunk(int chunkX, int chunkZ) { this.chunkX = chunkX; this.chunkZ = chunkZ; }
    int get(int x, int y, int z) {
        if (x < 0 || x >= SIZE || z < 0 || z >= SIZE || y < 0 || y >= HEIGHT) return World.AIR;
        return blocks[y * SIZE * SIZE + z * SIZE + x];
    }
    void set(int x, int y, int z, int type) {
        if (x < 0 || x >= SIZE || z < 0 || z >= SIZE || y < 0 || y >= HEIGHT) return;
        blocks[y * SIZE * SIZE + z * SIZE + x] = type;
    }
    void releaseGpu() {
        if (opaqueVbo != 0) { android.opengl.GLES30.glDeleteBuffers(1, new int[]{opaqueVbo}, 0); opaqueVbo = 0; }
        if (waterVbo != 0) { android.opengl.GLES30.glDeleteBuffers(1, new int[]{waterVbo}, 0); waterVbo = 0; }
        opaqueVertices = 0; waterVertices = 0;
    }
}
