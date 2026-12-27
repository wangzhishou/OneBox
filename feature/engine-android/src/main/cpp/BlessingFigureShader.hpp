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
out vec3 localPos;
flat out int finish;
flat out float blink;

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
const int HEAD=1, WING=2, HALO=3, BRANCH=4, BLOOM=5, HAND=6, STRING=7, ARROW=8, SCARF=9, HEM=10;
const int FACE=3;

float windupAt(float t) { return smoothstep(0.,.19,t)*(1.-smoothstep(.19,.29,t)); }
float unfold(float t) { return smoothstep(.16,.35,t)*(1.-smoothstep(.35,1.,t)); }
const vec2 grip=vec2(-18,-7);
float willowAngle(float windup,float release) { return -.21*windup+.52*release; }

void character(inout vec3 p, int id) {
    int j=int(joint);
    float t=pose.z, breath=sin(pose.w*1.9);
    float windup=max(action.y,windupAt(t));
    float release=unfold(t);
    // 用建模时的逆旋转还原局部面部坐标。表情跟随头部，斜视时也不会浮出面颊。
    if(finish==FACE && id!=GUANYIN) {
        if(id==CUPID) {
            localPos-=vec3(-13,44,0);
            localPos.xy=rot(-.39)*localPos.xy;
            localPos.xz=rot(.32)*localPos.xz;
        } else {
            localPos-=vec3(0,37,1);
            localPos.xy=rot(-.105)*localPos.xy;
        }
    }
    if (j==WING) {
        vec2 root=id==ANGEL?vec2(0.):vec2(-14.,-8.2);
        float side=sign(p.x-root.x);
        float shoulder=root.x+side*(id==ANGEL?12.:7.);
        pivot(p.xy,n.xy,vec2(shoulder,root.y),side*(.04*breath+.12*windup-.13*release));
        pivot(p.xz,n.xz,vec2(shoulder,-14),side*(.15*breath+(id==CUPID?.41:.62)*windup-.20*release));
    }
    if (id==CUPID) {
        float snap=smoothstep(.21,.325,t);
        float relax=.66*smoothstep(.5,.67,t)+.34*smoothstep(.67,.92,t);
        float pull=-10.*windup;
        if(j==HAND) {
            float reach=14.*smoothstep(.48,.67,t)*(1.-smoothstep(.67,.92,t));
            p.xy+=vec2(1.,.125)*(pull-4.*release+reach)*smoothstep(4.,31.,p.z);
        }
        if(j==STRING) {
            // 沿弓弦长度插值，释放到垂直位置时截面仍有厚度。
            float span=p.y>12.?50.5:51.5;
            float x=clamp(1.-abs(p.y-12.)/span,0.,1.);
            p.xy+=vec2(1.,.125)*(pull+41.*snap*(1.-relax))*x;
        }
        if(j==ARROW) {
            float flight=41.*snap+85.*smoothstep(.325,.47,t);
            p=vec3(0,12,39)+(p-vec3(0,12,39))*(1.-smoothstep(.36,.46,t)+smoothstep(.92,1.,t));
            p.xy+=vec2(1.,.125)*(pull+flight*(1.-smoothstep(.5,.64,t)));
        }
        if (j==SCARF) p.y+=sin(.12*p.x+pose.w*3.)*smoothstep(31.,77.,-p.x)*(3.+11.*release);
        pivot(p.xy,n.xy,vec2(0),.19*windup-.092*release);
        p.x+=-7.*windup+8.*release;
    } else if (id==GUANYIN) {
        if (j==BRANCH) pivot(p.xy,n.xy,grip,willowAngle(windup,release));
        if (j==BLOOM) {
            float open=release*smoothstep(6.,55.,length(p.xz));
            p.xz*=1.+.135*open;
            p.y+=4.*open;
        }
        if (j==HEAD) pivot(p.yz,n.yz,vec2(37,4),.088*windup-.032*release);
        if (j==HALO) p.xy=vec2(0,54)+(p.xy-vec2(0,54))*(1.+.29*release);
    } else {
        // 衣摆与滚边在腰线以下共用一个柔和的摆角。
        if(j==HEM) pivot(p.xy,n.xy,vec2(0,-25),smoothstep(25.,89.,-p.y)*(.046*breath-.102*release));
        if(j==HEAD && finish==FACE) blink=smoothstep(.25,.92,windup);
        if (j==HALO) {
            p.y+=2.*breath+7.*release;
            p.xz*=1.+.35*release;
        }
        if (j==HEAD) pivot(p.xy,n.xy,vec2(0,13),.044*breath+.06*release);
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
    float delay=id==CUPID?.31:.18;
    float t=heartRing?(burst.z-.31)/1.85:(burst.z-delay-.43*c)/(1.22+.70*d);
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
        origin=vec3(0,-56,0);
        if(batch==1) {
            // 取每滴甘露离枝瞬间的叶尖位置，和场景 1.1 秒的祈福动作对齐。
            float launch=(.18+.43*c)/1.1;
            mat2 swing=rot(willowAngle(windupAt(launch),unfold(launch)));
            origin=vec3(grip+swing*(vec2(-39.3,20.2)-grip),34.);
            size*=.76;
        }
        flight=vec3((batch==1?46.:0.)+side*(31.+99.*a),0,118.*cos(angle))*r;
        flight.y=(batch==1?390.:530.)*t+(b-.5)*170.*t-570.*t*t;
    } else if(id==ANGEL) {
        origin=vec3(side*(46.+47.*b),5.+b*42.+a*16.,-19.);
        flight=vec3(side*(-14.+77.*a),0,119.*cos(angle))*r;
        flight.x+=17.*sin(8.*t+angle)*r;
        flight.y=192.*t+228.*d*t-525.*t*t;
    } else {
        origin=vec3(74,21,39);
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
    vec3 focus=id==GUANYIN ? vec3(0,44,17) : (id==CUPID ? vec3(-7,44,22) : vec3(0,37,24));
    orbit(focus,unused,pose.xy);
    float face=length((center.xy-focus.xy)*vec2(1.,1.18));
    center.z-=120.*(1.-smoothstep(28.,55.,face))*smoothstep(0.,.2,t);
    float clearance=id==GUANYIN?18.:32.;
    center.z=min(center.z,focus.z-24.+smoothstep(clearance,clearance+18.,face)*400.);
    p=center+size*p;
}
void main() {
    vec3 p=position;
    n=normal;
    blink=0.;
    localPos=position;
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
in vec3 localPos;
uniform vec4 action;
flat in int finish;
flat in float blink;
out vec4 color;

// 眉眼和唇色用原始面部坐标描绘，曲线随头部透视、俯仰和深度测试一起变化。
float stroke(float d, float aa) { return 1.-smoothstep(-aa,aa,d); }
vec3 complexion(vec3 skin,vec2 p) {
    p.x=abs(p.x);
    float aa=max(.035,.54*fwidth(p.y));
    vec2 cheek=(p-vec2(7.6,40.5))/vec2(3.84,2.55);
    skin=mix(skin,vec3(1.,.49,.43),.42*exp(-dot(cheek,cheek)));
    float x=(p.x-5.94)/3.04;
    float arch=1.-x*x;
    float brow=max(abs(p.y-48.18-.97*arch+.13*x)-.47*arch,abs(x)-1.);
    float lid=max(abs(p.y-44.46+1.13*arch-.16*x)-.55*arch,abs(x)-1.);
    skin=mix(skin,vec3(.105,.068,.084),stroke(min(brow,lid),aa));
    float u=p.x/2.86;
    float lip=34.14+.91*u*u;
    float bow=.57*(1.-u*u)+.14*exp(-25.*(u-.38)*(u-.38));
    float mouth=max(abs(p.y-lip)-bow,u-1.);
    skin=mix(skin,vec3(.94,.32,.35),stroke(mouth,aa));
    return mix(skin,vec3(.68,.16,.18),.74*stroke(abs(p.y-lip)-.13*(1.-u*u),aa)*stroke(u-1.,aa));
}

// 以眼眶切线为基准画弧形睫毛、琥珀色虹膜和双高光。
vec3 cherubFace(vec2 p,bool cupid) {
    float aa=max(.04,.56*fwidth(p.y));
    bool wink=cupid && p.x>0.;
    p.x=abs(p.x);
    vec2 cheek=(p-vec2(18.1,-11.6))/vec2(6.8,4.95);
    vec3 skin=mix(base,vec3(1.,.54,.44),.65*exp(-dot(cheek,cheek)));
    vec2 e=p-vec2(13.75,-3.8);
    float u=e.x/5.55;
    float brow=1.-(u+.19)*(u+.19);
    skin=mix(skin,cupid?vec3(.71,.29,.12):vec3(.69,.365,.145),
        stroke(abs(e.y-(cupid?9.12:9.45)-1.48*brow+.55*u)-.76*brow,aa));
    vec3 coffee=vec3(.265,.115,.069);
    float line;
    if(wink) {
        float arc=1.-u*u;
        line=abs(e.y-2.69*arc-.86*u)-1.08*arc;
    } else {
        float socket=length(e*vec2(1.,.875))-5.55;
        float upper=6.35*sqrt(max(0.,1.-u*u));
        float closed=-2.13+1.94*u*u;
        float lidHeight=mix(upper,closed,blink);
        vec2 iris=e+vec2(.92,1.04);
        float r=length(iris*vec2(1.,.865));
        vec3 amber=mix(vec3(.23,.087,.04),vec3(.56,.283,.115),smoothstep(-1.,5.,-iris.y));
        amber=mix(amber,coffee,stroke(r-3.57,aa));
        vec3 eye=mix(amber,vec3(1.,.985,.942),smoothstep(4.73-aa,4.73+aa,r));
        vec2 sparkle=vec2(cupid?1.45:1.15,-2.27);
        eye=mix(eye,vec3(1.),stroke(length(iris+sparkle)-1.26,aa));
        eye=mix(eye,vec3(1.,.86,.55),stroke(length(iris-vec2(1.94,-2.56))-.56,aa));
        skin=mix(skin,eye,stroke(max(socket,e.y-lidHeight),aa)*(1.-blink*blink));
        line=max(abs(e.y-lidHeight)-.91*(1.-.62*u*u),abs(e.x)-5.56);
        // 睁眼时保留外眼角的弧长，眨眼时保留弧线而收起高光。
        line=mix(max(abs(socket)-.89+.032*e.x,-e.y-.2),line,smoothstep(0.,.18,blink));
    }
    vec2 lash=e-vec2(5.,1.24);
    float tip=clamp(lash.x/2.48,0.,1.);
    float flick=max(abs(lash.y-1.69*tip*tip)-.92*(1.-tip),max(-lash.x,lash.x-2.48));
    float lid=stroke(min(line,flick+blink),aa);
    skin=mix(skin,coffee,lid);
    float x=p.x/4.51;
    float smile=max(abs(p.y+14.5-1.95*x*x)-.55*(1.-.85*x*x),p.x-4.6);
    return mix(skin,vec3(.77,.264,.158),stroke(smile,aa));
}

vec3 figureLight(vec3 N,float key,float h,float edge) {
    // 光背两面共用莲纹，背面的刻纹更深，正面降低对比度给面部留白。
    if(finish==4) {
        vec2 q=localPos.xy-vec2(0.,54.);
        float r=length(q);
        float angle=atan(q.y,q.x+1.e-5);
        float ray=.5+.5*cos(angle*32.);
        float ridge=abs(r-30.-6.*cos(8.*angle));
        float line=1.-smoothstep(.09,.52,ridge);
        float strength=localPos.z < -31. ? 1. : .32;
        return mix(vec3(1.,.77,.38),vec3(1.,.937,.78),smoothstep(0.,40.,r))
            +strength*(.035*ray+line*.13)*vec3(0.,1.,1.2)
            -vec3(.0,.12,.18)*smoothstep(36.,42.,r);
    }
    vec3 R=reflect(vec3(0,0,-1),N);
    if(finish==1) {
        vec3 gold=mix(vec3(.68,.32,.06),vec3(1.,.77,.29),smoothstep(-.38,.34,R.y));
        gold+=vec3(.31,.21,.09)*smoothstep(.42,.95,-R.y);
        float strip=1.-smoothstep(.025,.29,abs(R.x-.57*R.z+.1));
        return gold+vec3(1.,.86,.53)*(.54*strip+.78*pow(h,18.)+.38*edge);
    }
    vec3 albedo=base;
    bool guanyin=action.x==9.;
    if(finish==3 && localPos.z>6.) {
        albedo=guanyin ? complexion(base,localPos.xy) : cherubFace(localPos.xy,action.x==11.);
    }
    float wrap=clamp(.49+.51*key,0.,1.);
    float fill=max(dot(N,normalize(vec3(.92,.26,.38))),0.);
    vec3 diffuse=mix(vec3(.54,.49,.59),vec3(1.06,1.036,.998),wrap);
    diffuse+=vec3(.1,.13,.185)*fill;
    // 白纱与冠冕挡住部分顶光，颏下留一段柔和半影。
    if(finish==3) {
        float shadow=guanyin?smoothstep(48.,58.,localPos.y):smoothstep(4.,17.,localPos.y);
        diffuse*=1.-vec3(.16,.20,.23)*shadow;
    }
    if(!guanyin && finish==0 && localPos.y>-3. && localPos.y<19.) {
        vec3 chin=action.x==10.?vec3(0,10,5):vec3(-8,17,6);
        float d=length((localPos-chin)*vec3(.043,.085,.051));
        diffuse*=1.-vec3(.18,.24,.25)*(1.-smoothstep(.35,1.,d));
    }
    if(guanyin && finish==0 && localPos.y>18. && localPos.y<33.) {
        float d=length((localPos-vec3(0.,28.,11.))*vec3(.074,.13,.10));
        diffuse*=1.-vec3(.17,.25,.29)*(1.-smoothstep(.28,1.,d));
    }
    vec3 lit=albedo*diffuse;
    lit+=vec3(.084,.047,.032)*max(0.,-N.y)*albedo;
    lit+=vec3(.32,.226,.136)*edge*(.6+.4*N.y);
    lit+=(finish==2?.52:.064)*pow(h,finish==2?49.:24.);
    return lit;
}
void main() {
    vec3 N=normalize(n);
    vec3 L=normalize(vec3(-.48,.76,.65));
    float key=dot(N,L);
    float edge=pow(max(0.,1.-abs(N.z)),3.);
    float fill=clamp(.46+.54*key,0.,1.);
    vec3 halfDir=normalize(L+vec3(0,0,1));
    float h=max(dot(N,halfDir),0.);
    if(action.z==0.) {
        color=vec4(figureLight(N,key,h,edge),1.);
        return;
    }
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
uniform bool isGuanyin;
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
        color=vec4(c*exp(-ao*(isGuanyin ? vec3(.031,.038,.044) : vec3(.039,.058,.072))),1.);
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
