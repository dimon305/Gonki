package com.tiniminy.blockworld;

import android.opengl.GLES30;

final class ShaderUtils {
    private ShaderUtils() {}
    static int createProgram() {
        String vertex = "#version 300 es\nprecision highp float;\n"
          + "layout(location=0) in vec3 aPosition;\nlayout(location=1) in vec3 aNormal;\nlayout(location=2) in vec4 aColor;\n"
          + "uniform mat4 uVP;\nuniform mat4 uModel;\nuniform float uTime;\nuniform float uWater;\n"
          + "out vec3 vWorldPos;\nout vec3 vNormal;\nout vec4 vColor;\nvoid main(){\n"
          + "vec3 p=aPosition; if(uWater>0.5){p.y += sin(p.x*0.68+uTime*1.25)*0.035 + cos(p.z*0.53+uTime)*0.025;}\n"
          + "vec4 world=uModel*vec4(p,1.0); vWorldPos=world.xyz; vNormal=normalize(mat3(uModel)*aNormal); vColor=aColor; gl_Position=uVP*world; }\n";
        String fragment = "#version 300 es\nprecision highp float;\nin vec3 vWorldPos;\nin vec3 vNormal;\nin vec4 vColor;\n"
          + "uniform vec3 uCameraPos;\nuniform vec3 uFogColor;\nuniform vec3 uLightDir;\nuniform float uFogDensity;\nuniform float uLightPower;\nuniform float uWater;\nout vec4 fragColor;\n"
          + "float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}\nvoid main(){\n"
          + "vec3 n=normalize(vNormal); float diffuse=max(dot(n,normalize(uLightDir)),0.0); float light=0.43+diffuse*(0.50+0.42*uLightPower);\n"
          + "float grain=mix(0.975,1.025,hash(floor(vWorldPos.xz))); vec3 color=vColor.rgb*light*grain;\n"
          + "if(uWater>0.5){float fresnel=pow(1.0-max(dot(normalize(uCameraPos-vWorldPos),n),0.0),2.0); color=mix(color,vec3(0.42,0.72,0.92),fresnel*0.32);}\n"
          + "float dist=length(uCameraPos-vWorldPos); float fog=clamp(exp(-dist*uFogDensity),0.0,1.0); color=mix(uFogColor,color,fog);\n"
          + "float alpha=uWater>0.5?vColor.a:1.0; fragColor=vec4(color,alpha); }\n";
        int vs=compile(GLES30.GL_VERTEX_SHADER,vertex), fs=compile(GLES30.GL_FRAGMENT_SHADER,fragment);
        int program=GLES30.glCreateProgram(); GLES30.glAttachShader(program,vs); GLES30.glAttachShader(program,fs); GLES30.glLinkProgram(program);
        int[] status=new int[1]; GLES30.glGetProgramiv(program,GLES30.GL_LINK_STATUS,status,0); String log=GLES30.glGetProgramInfoLog(program);
        GLES30.glDeleteShader(vs); GLES30.glDeleteShader(fs);
        if(status[0]==0){GLES30.glDeleteProgram(program); throw new IllegalStateException("Shader link failed: "+log);}
        return program;
    }
    private static int compile(int type,String source) {
        int shader=GLES30.glCreateShader(type); GLES30.glShaderSource(shader,source); GLES30.glCompileShader(shader);
        int[] status=new int[1]; GLES30.glGetShaderiv(shader,GLES30.GL_COMPILE_STATUS,status,0); String log=GLES30.glGetShaderInfoLog(shader);
        if(status[0]==0){GLES30.glDeleteShader(shader); throw new IllegalStateException("Shader compile failed: "+log);}
        return shader;
    }
}
