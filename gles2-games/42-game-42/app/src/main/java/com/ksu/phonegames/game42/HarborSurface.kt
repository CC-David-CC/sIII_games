package com.ksu.phonegames.game42

/** The road and walls share a single mipmapped GLES 2 texture. Opaque walls
 * write their own depth exactly once, including at grazing camera angles. */
internal object HarborSurface {
    const val VERTEX="""
        attribute vec3 pos;
        attribute vec4 color;
        uniform mat4 pv;
        uniform vec4 tint;
        uniform float opacity;
        uniform float fog;
        uniform float facade;
        varying lowp vec4 v;
        varying mediump vec4 surface;
        varying lowp vec3 paint;
        void main(){
            gl_Position=pv*vec4(pos,1.);
            float tag=floor(255.*color.a+.5);
            float haze=fog*smoothstep(50.,335.,gl_Position.w);
            vec3 base=color.rgb;
            if(tag==200.){
                // The 155 mm lettering becomes unreliable below two pixels.
                base=mix(vec3(1.,.937,.788),base,smoothstep(28.,74.,gl_Position.w));
            }
            vec3 lit=mix(base,tint.rgb,tint.a);
            v=vec4(mix(lit,mix(vec3(.99,.84,.67),vec3(.43,.40,.56),tint.a),haze),opacity);
            surface=vec4(pos.xz*.125,tag<.5?fog:0.,0.);
            if(tag>.5 && tag<180.){
                // 20 m by four floors, with the first band below the roof.
                float side=step(128.,tag);
                float top=(tag-128.*side-1.)*.25;
                surface.xy=vec2(mix(pos.x,pos.z,side)/20.,(top-pos.y)/12.);
                surface.w=facade*(1.-haze)*(1.-tint.a);
            }
            paint=color.rgb;
        }
    """
    const val FRAGMENT="""
        varying lowp vec4 v;
        varying mediump vec4 surface;
        varying lowp vec3 paint;
        uniform sampler2D material;
        void main(){
            lowp vec4 texel=texture2D(material,surface.xy);
            lowp vec3 finish=texel.g*(vec3(.19,.34,.43)-paint)
                           +texel.b*(vec3(1.,.94,.79)-paint)
                           +texel.a*(vec3(1.,.80,.48)-paint);
            gl_FragColor=vec4(v.rgb*(1.+surface.z*(texel.r-.5))+surface.w*finish,v.a);
        }
    """
}
