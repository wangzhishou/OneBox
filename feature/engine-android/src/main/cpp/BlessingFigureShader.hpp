#pragma once

namespace onebox::android::blessing {

constexpr const char* figureVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 position;
layout(location=1) in vec3 normal;
layout(location=2) in vec4 material;
layout(location=3) in float joint;
uniform vec4 stage;    // centre UV and pixels per model unit in UV
uniform vec4 pose;     // yaw, pitch, elapsed fraction, clock
uniform vec4 burst;    // launch yaw & pitch, age, strength
uniform vec4 action;   // character, charge, batch, seed
out vec3 n;
out vec3 base;
flat out int finish;

mat2 rot(float a) {
    float c=cos(a), s=sin(a);
    return mat2(c,s,-s,c);
}
void pivot(inout vec2 p, inout vec2 v, vec2 origin, float a) {
    mat2 r=rot(a);
    p=origin+r*(p-origin);
    v=r*v;
}
void orbit(inout vec3 p, inout vec3 v, vec2 angles) {
    pivot(p.xz,v.xz,vec2(0),-angles.x);
    pivot(p.yz,v.yz,vec2(0),angles.y);
}
float hash(float v) {
    vec3 p=fract(vec3(v)*vec3(.1031,.1030,.0973));
    p+=dot(p,p.yzx+33.33);
    return fract((p.x+p.y)*p.z);
}
const int GUANYIN=9, ANGEL=10, CUPID=11;
const int HEAD=1, WING=2, HALO=3, BRANCH=4, BLOOM=5, HAND=6, STRING=7, ARROW=8, SCARF=9;
const int FACE=3;

void character(inout vec3 p, int id) {
    int j=int(joint);
    float t=pose.z, breath=sin(pose.w*1.9);
    float windup=max(action.y,smoothstep(0.,.19,t)*(1.-smoothstep(.19,.29,t)));
    float release=smoothstep(.16,.35,t)*(1.-smoothstep(.35,1.,t));
    if (finish==FACE) {
        vec2 cheek=(abs(p.xy-vec2(0,30))-vec2(18,0))/vec2(7,5);
        if (id==GUANYIN) cheek=(abs(p.xy-vec2(0,36))-vec2(9,0))/vec2(4,3);
        if (id==CUPID) cheek=(abs(rot(-.245)*(p.xy-vec2(-14,34))+vec2(0,10))-vec2(18,0))/vec2(7,5);
        base=mix(base,vec3(1.,.36,.34),(id==GUANYIN?.37:.55)*exp(-dot(cheek,cheek)));
    }
    if (j==WING) {
        vec2 root=vec2(id==ANGEL?0.:-20.,0.);
        float side=sign(p.x-root.x);
        pivot(p.xy,n.xy,root,side*(.048*breath+.29*windup-.24*release));
        pivot(p.xz,n.xz,vec2(root.x,-14),side*(.16*breath+(id==CUPID?.41:.73)*windup-.20*release));
    }
    if (id==CUPID) {
        float draw=-12.*windup+19.*release;
        if (j==HAND || j==STRING) {
            float weight=j==STRING ? clamp((43.-p.x)/58.,0.,1.) : smoothstep(3.,34.,p.z);
            p.xy+=vec2(draw,draw*.145)*weight;
        }
        if (j==ARROW) {
            p.xy+=vec2(1.,.145)*(-12.*windup+80.*smoothstep(.20,.33,t)*(1.-smoothstep(.65,.78,t)));
            p=vec3(0,0,39)+(p-vec3(0,0,39))*(1.-smoothstep(.27,.35,t)+smoothstep(.78,.95,t));
        }
        if (j==SCARF) p.y+=sin(.12*p.x+pose.w*3.)*smoothstep(31.,77.,-p.x)*(3.+11.*release);
        pivot(p.xy,n.xy,vec2(0),.19*windup-.092*release);
        p.x+=-7.*windup+8.*release;
    } else if (id==GUANYIN) {
        if (j==BRANCH) pivot(p.xy,n.xy,vec2(-22,-13),-.5*windup+.68*release);
        if (j==BLOOM) {
            float open=release*smoothstep(6.,55.,length(p.xz));
            p.xz*=1.+.25*open;
            p.y+=10.*open;
        }
        if (j==HEAD) pivot(p.yz,n.yz,vec2(40,4),.105*windup-.04*release);
        if (j==HALO) p.xy=vec2(0,47)+(p.xy-vec2(0,47))*(1.+.29*release);
    } else {
        if (j==HALO) {
            p.y+=2.*breath+7.*release;
            p.xz*=1.+.35*release;
        }
        if (j==HEAD) pivot(p.xy,n.xy,vec2(0,16),.055*breath+.099*release);
    }
    if(id!=GUANYIN) p.y+=breath*2.7+10.*release-6.*windup;
    p*=1.+.05*action.y;
    orbit(p,n,pose.xy);
}

// 同一批网格实例沿不同的抛物线飞行。发射后只用点击时的相机角度，转动人物不牵动已飞出的粒子。
void shower(inout vec3 p, int id) {
    int batch=int(action.z);
    float i=float(gl_InstanceID);
    float seed=i+action.w*197.+action.z*73.;
    float a=hash(seed+.1), b=hash(seed+.2), c=hash(seed+.3), d=hash(seed+.4);
    float power=burst.w>1.35?1.:0.;
    bool heartRing=id==CUPID && batch==2;
    float t=heartRing?(burst.z-.31)/1.85:(burst.z-.18-.43*c)/(1.22+.70*d);
    if(t<=0. || t>=1.) {
        p=vec3(0.,0.,-400.);
        return;
    }
    float size=smoothstep(0.,.072,t)*(1.-smoothstep(.66,1.,t))*(.55+.72*b+.22*power);
    float side=mod(i,2.)*2.-1.;
    float angle=i*2.39996+action.w+action.z*.72;
    float r=1.-(1.-t)*(1.-t)*(1.-t);
    vec3 origin, flight;
    if (id==GUANYIN) {
        origin=batch==1 ? vec3(-62,8,35) : vec3(0,-56,0);
        flight=vec3((batch==1?46.:0.)+side*(31.+99.*a),0,118.*cos(angle))*r;
        flight.y=(batch==1?390.:530.)*t+(b-.5)*170.*t-570.*t*t;
    } else if(id==ANGEL) {
        origin=vec3(side*(25.+30.*b),23.+a*31.,-10.);
        flight=vec3(side*(-14.+77.*a),0,119.*cos(angle))*r;
        flight.x+=17.*sin(8.*t+angle)*r;
        flight.y=192.*t+228.*d*t-525.*t*t;
    } else {
        origin=vec3(63,9,38);
        flight=vec3(-53.+(87.+72.*a)*cos(angle),sin(angle)*(98.+72.*a),125.*(d-.5))*r;
        flight.y+=145.*t-229.*t*t;
        if(batch==2) {
            // 粉色宝石先围成一颗完整的心，短暂停留后各自散落。
            float phase=6.283185*(i+.5)/(32.+32.*power);
            float x=sin(phase);
            vec3 heart=vec3(97.*x*x*x,92.*cos(phase)-41.*cos(2.*phase)-10.*cos(3.*phase)+23.,15.);
            vec3 target=heart+smoothstep(.46,.98,t)*vec3(86.*(b-.5),-125.*a,95.*(d-.5));
            vec3 unused=vec3(0.);
            orbit(origin,unused,burst.xy);
            flight=(target-origin)*smoothstep(0.,.32,t);
            size*=1.-.36*power;
        } else if(batch==1) {
            vec2 velocity=vec2(flight.x,flight.y-85.*t*t);
            pivot(p.xy,n.xy,vec2(0),atan(velocity.y,velocity.x));
        }
    }
    // 保持眼周留白，中心经过的粒子从人物后方掠过。
    vec3 unused=vec3(0);
    if(!heartRing) orbit(origin,unused,burst.xy);
    if(batch==1 && id==ANGEL) base=mix(base,vec3(.63,.82,1.),.46);
    if(batch==2 && id!=ANGEL) base=mix(base,vec3(1.,.72,.59),.55*a);
    if(batch==3) {
        size*=.3+.75*abs(sin(t*14.+angle));
        pivot(p.xy,n.xy,vec2(0),t+angle);
    } else if (heartRing) {
        pivot(p.xy,n.xy,vec2(0),.26*sin(t*12.+angle));
    } else if (id!=CUPID || batch!=1) {
        pivot(p.xz,n.xz,vec2(0),angle+side*t*6.);
        pivot(p.xy,n.xy,vec2(0),side*(.8+4.*t)+1.4*sin(7.*t+angle));
    }
    vec3 center=origin+flight;
    float face=length((center.xy-vec2(id==CUPID?-14.:0.,40.))*vec2(1.,1.18));
    center.z-=120.*(1.-smoothstep(28.,55.,face))*smoothstep(0.,.2,t);
    p=center+size*p;
}
void main() {
    vec3 p=position;
    n=normal;
    base=material.rgb;
    finish=int(material.a*255.+.5);
    int id=int(action.x);
    if(action.z==0.) character(p,id); else shower(p,id);
    float w=1.-p.z/640.;
    gl_Position=vec4((2.*stage.xy-1.)*w+2.*p.xy*stage.zw,-p.z/286.*w,w);
}
)";

constexpr const char* figureFrag=R"(#version 300 es
precision highp float;
in vec3 n;
in vec3 base;
flat in int finish;
out vec4 color;
void main() {
    vec3 N=normalize(n);
    vec3 L=normalize(vec3(-.48,.76,.65));
    float key=dot(N,L);
    float edge=pow(max(0.,1.-abs(N.z)),3.);
    float fill=clamp(.46+.54*key,0.,1.);
    vec3 halfDir=normalize(L+vec3(0,0,1));
    float h=max(dot(N,halfDir),0.);
    vec3 lit=base*mix(vec3(.69,.56,.57),vec3(1.065,1.035,1.02),fill);
    lit+=vec3(.12,.15,.19)*max(0.,dot(N,vec3(.82,.24,.34)));
    lit+=edge*vec3(.26,.19,.09)*(.6+.4*N.y);
    lit+=(finish==2?.45:.069)*pow(h,finish==2?60.:19.);
    if(finish==1) {
        vec3 R=reflect(vec3(0,0,-1),N);
        lit=base*(.66+.34*key+.26*sin(R.y*8.));
        lit+=vec3(.76,.54,.26)*pow(abs(R.x),5.)+.55*vec3(1.,.79,.35)*edge;
        lit+=vec3(1.,.95,.62)*(.57*pow(h,24.)+.48*smoothstep(.7,1.,R.y));
    }
    if(finish==4) lit=base;
    color=vec4(lit,1);
}
)";

// 深度差的对向采样消除斜面自身遮蔽，在手掌、发卷、羽毛与衣褶交接处保留接触暗部。
constexpr const char* finishFrag=R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform highp sampler2D depthMap;
uniform sampler2D paint;
uniform vec4 stage;
uniform vec4 aura;
out vec4 color;
float occluder(vec2 offset, float z, float radius) {
    float d=(z-texture(depthMap,vUv+offset).r)*572.;
    return clamp(d/radius,-1.,1.)*(1.-smoothstep(6.,25.,abs(d)));
}
void main() {
    float z=texture(depthMap,vUv).r;
    vec2 p=(vUv-stage.xy)/stage.zw;
    if(z<1.) {
        vec3 c=texture(paint,vUv).rgb;
        float ao=0.;
        float phi=6.283*fract(52.982*fract(dot(gl_FragCoord.xy,vec2(.06711,.005837))));
        vec2 axis=vec2(cos(phi),sin(phi));
        for(int i=0;i<8;i++) {
            float r=1.15+float(i)*1.18;
            vec2 delta=axis*r*stage.zw;
            ao+=max(0.,occluder(delta,z,r)+occluder(-delta,z,r)-.145);
            axis=mat2(.363,.932,-.932,.363)*axis;
        }
        color=vec4(c*exp(-ao*vec3(.039,.058,.072)),1.);
    } else {
        float d=length(p);
        float q=length(vec2(p.x*.025,(p.y+99.)*.147));
        float shadow=.16*exp(-q*q);
        if (aura.w<.001) {
            color=vec4(vec3(.18,.09,.14)*shadow,shadow);
            return;
        }
        float angle=atan(p.y,p.x);
        float spoke=pow(.5+.5*cos(22.*angle+.012*d),5.);
        float ring=d-70.-(1.-aura.w)*91.;
        float glow=aura.w*((.21+spoke*.50)*exp(-.00022*(d-76.)*(d-76.))
                         +.36*exp(-.3*ring*ring)+.13*exp(-.01*ring*ring));
        color=vec4(aura.rgb*glow+vec3(.18,.09,.14)*shadow,glow+shadow);
    }
}
)";
} // namespace onebox::android::blessing
