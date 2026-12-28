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
out vec3 viewVector;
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
const int HEAD=1, WING=2, HALO=3, BRANCH=4, BLOOM=5, HAND=6, STRING=7, ARROW=8, SCARF=9, HEM=10, BOW_LIMB=11;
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
        // 飞羽比翼根迟半拍，翼尖在展翅时向反方向回弯。
        float reach=abs(p.x-shoulder)/(id==ANGEL?94.:55.);
        float lag=smoothstep(.28,1.,reach);
        float flap=.15*breath+(id==CUPID?.41:.62)*windup-.20*release;
        float bend=lag*(.085*breath+.14*windup-.18*unfold((t-.036)/.964));
        pivot(p.xy,n.xy,vec2(shoulder,root.y),side*(.04*breath+.12*windup-.13*release));
        pivot(p.xz,n.xz,vec2(shoulder,-14),side*(flap-bend));
    }
    if (id==CUPID) {
        float snap=smoothstep(.21,.325,t);
        float relax=.66*smoothstep(.5,.67,t)+.34*smoothstep(.67,.92,t);
        float pull=-10.*windup;
        if(j==HAND) {
            float reach=18.*smoothstep(.48,.67,t)*(1.-smoothstep(.67,.92,t));
            p.xy+=vec2(1.,.125)*(pull-4.*release+reach)*smoothstep(4.,31.,p.z);
        }
        // 两段弓臂绕握柄两端弯曲，弦端跟随弓梢，搭箭点跟随拉弦手。
        const float travel=50.;
        if(j==BOW_LIMB || j==STRING) {
            float side=p.y>12.?1.:-1.;
            vec2 hinge=vec2(57.,11.5+side*11.5);
            float flex=side*(.14*windup-.20*snap*(1.-relax));
            if(j==BOW_LIMB) {
                pivot(p.xy,n.xy,hinge,flex);
            } else {
                vec2 tip=vec2(42.,11.5+side*51.);
                vec2 end=hinge+rot(flex)*(tip-hinge);
                vec2 nock=vec2(0.,12.);
                vec2 draw=nock+vec2(1.,.125)*(pull+travel*snap*(1.-relax));
                vec2 line=tip-nock;
                float u=clamp(dot(p.xy-nock,line)/dot(line,line),0.,1.);
                p.xy+=mix(draw-nock,end-tip,u);
            }
        }
        if(j==ARROW) {
            float flight=travel*snap+85.*smoothstep(.325,.47,t);
            p=vec3(0,12,39)+(p-vec3(0,12,39))*(1.-smoothstep(.36,.46,t)+smoothstep(.92,1.,t));
            p.xy+=vec2(1.,.125)*(pull+flight*(1.-smoothstep(.5,.64,t)));
        }
        if (j==SCARF) p.y+=sin(.12*p.x+pose.w*3.)*smoothstep(31.,77.,-p.x)*(3.+11.*release);
        pivot(p.xy,n.xy,vec2(0),.19*windup-.092*release);
        p.x+=-7.*windup+8.*release;
    } else if (id==GUANYIN) {
        if (j==BRANCH) pivot(p.xy,n.xy,grip,willowAngle(windup,release));
        if (j==BLOOM) {
            // 莲心固定，外瓣先舒展，内瓣随之向外翻。
            float radius=length(p.xz);
            float high=smoothstep(-81.,-46.,p.y);
            float open=mix(release,unfold((t-.045)/.955),high)*smoothstep(14.,59.,radius);
            vec2 outward=p.xz/max(radius,.001);
            vec2 section=vec2(radius,p.y), normal=vec2(dot(n.xz,outward),n.y);
            pivot(section,normal,vec2(24.,-82.),-.19*open);
            p.xz=outward*section.x;
            p.y=section.y+4.*open;
            n.xz+=outward*(normal.x-dot(n.xz,outward));
            n.y=normal.y;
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
    viewVector=vec3(0,0,640)-p;
    float w=viewVector.z/640.;
    gl_Position=vec4((2.*stage.xy-1.)*w+2.*p.xy*stage.zw,-p.z/286.*w,w);
}
)";

constexpr const char* figureFrag=R"(#version 300 es
precision highp float;
in vec3 n;
in vec3 viewVector;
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
    float aa=clamp(.54*max(fwidth(p.x),fwidth(p.y)),.035,.72);
    vec2 cheek=(p-vec2(7.6,40.5))/vec2(3.84,2.55);
    skin=mix(skin,vec3(1.,.49,.43),.42*exp(-dot(cheek,cheek)));
    float x=(p.x-5.94)/3.04;
    float arch=1.-x*x;
    float brow=max(abs(p.y-48.18-.97*arch+.13*x)-.47*arch,abs(x)-1.);
    float lid=max(abs(p.y-44.46+1.13*arch-.16*x)-.55*arch,abs(x)-1.);
    skin=mix(skin,vec3(.105,.068,.084),stroke(min(brow,lid),aa));
    float u=p.x/2.86;
    float lip=33.86+.85*u*u;
    float bow=.65*(1.-u*u)+.14*exp(-25.*(u-.38)*(u-.38));
    float mouth=max(abs(p.y-lip)-bow,u-1.);
    skin=mix(skin,vec3(.918,.363,.39),stroke(mouth,aa));
    return mix(skin,vec3(.68,.22,.24),.74*stroke(abs(p.y-lip)-.13*(1.-u*u),aa)*stroke(u-1.,aa));
}

// 以眼眶切线为基准画弧形睫毛、琥珀色虹膜和双高光。
vec3 cherubFace(vec2 p,bool cupid) {
    float aa=clamp(.52*max(fwidth(p.x),fwidth(p.y)),.04,1.);
    bool wink=cupid && p.x>0.;
    float side=sign(p.x);
    p.x=abs(p.x);
    vec2 cheek=(p-vec2(18.1,-11.6))/vec2(6.8,4.95);
    vec3 skin=mix(base,vec3(1.,.54,.44),.65*exp(-dot(cheek,cheek)));
    vec2 e=p-vec2(13.75,-3.8);
    float u=e.x/5.55;
    float brow=1.-(u+.19)*(u+.19);
    skin=mix(skin,cupid?vec3(.55,.23,.11):vec3(.52,.284,.123),
        stroke(abs(e.y-(cupid?9.12:9.45)-1.48*brow+.55*u)-.76*brow,aa));
    vec3 coffee=vec3(.216,.099,.069);
    float line;
    if(wink) {
        float arc=1.-u*u;
        line=abs(e.y-2.69*arc-.86*u)-1.08*arc;
    } else {
        float socket=length(e*vec2(1.,.875))-5.55;
        float upper=6.35*sqrt(max(0.,1.-u*u));
        float closed=-2.13+1.94*u*u;
        float lidHeight=mix(upper,closed,blink);
        vec2 iris=e+vec2(cupid?1.24:.73,.87);
        float r=length(iris*vec2(1.,.865));
        vec3 amber=mix(vec3(.23,.087,.04),vec3(.56,.283,.115),smoothstep(-1.,5.,-iris.y));
        amber=mix(amber,coffee,stroke(r-3.57,aa));
        vec3 eye=mix(amber,vec3(1.,.985,.942),smoothstep(4.73-aa,4.73+aa,r));
        // 两只眼反射同一扇窗。瞳孔随五官镜像，反光仍落在同侧。
        vec2 cornea=iris*vec2(side,1.);
        eye=mix(eye,vec3(1.),stroke(length(cornea-vec2(1.59,2.21))-1.23,aa));
        eye=mix(eye,vec3(1.,.86,.55),stroke(length(cornea-vec2(-1.82,-2.61))-.57,aa));
        skin=mix(skin,eye,stroke(max(socket,e.y-lidHeight),aa)*(1.-blink*blink));
        line=max(abs(e.y-lidHeight)-.91*(1.-.62*u*u),abs(e.x)-5.56);
        // 睁眼时保留外眼角的弧长，眨眼时保留弧线而收起高光。
        line=mix(max(abs(socket)-.89+.032*e.x,-e.y-.2),line,smoothstep(0.,.18,blink));
    }
    vec2 lash=e-vec2(5.,1.24);
    float tip=clamp(lash.x/2.48,0.,1.);
    float flick=max(abs(lash.y-1.69*tip*tip)-.84*(1.-tip),max(-lash.x,lash.x-2.48));
    float lid=stroke(min(line,flick+blink),aa);
    skin=mix(skin,coffee,lid);
    float x=p.x/4.51;
    float smile=max(abs(p.y+14.5-1.95*x*x)-.55*(1.-.85*x*x),p.x-4.6);
    return mix(skin,vec3(.77,.264,.158),stroke(smile,aa));
}

const int SATIN=0, METAL=1, GLOSS=2, FACE=3, LIGHT=4, SKIN=5, HAIR=6, FEATHER=7;

// 在与财神相同的暖主光、冷补光下以线性光强混合，亮部平滑过渡，白衣仍能看出褶皱。
vec3 displayColor(vec3 light) {
    vec3 excess=max(light-.76,0.);
    return pow(min(light,.76)+excess/(1.+4.167*excess),vec3(1./2.2));
}

vec3 polishedGold(vec3 R,float edge,float h) {
    vec3 env=mix(vec3(.93,.57,.21),vec3(1.46,1.28,1.13),smoothstep(-.17,.16,R.y));
    env*=.51+.49*smoothstep(.0,.27,abs(R.y+.12));
    float strip=abs(.88*R.x-.39*R.z+.15*R.y-.65);
    env+=1.85*(1.-smoothstep(.01,.17,strip))*smoothstep(-.5,-.26,R.z);
    env+=1.28*pow(max(0.,dot(R,normalize(vec3(-.45,-.71,.67)))),6.);
    env+=9.*pow(h,52.)+1.28*smoothstep(.77,.94,-R.x)*smoothstep(-.05,.53,R.y);
    return env*mix(vec3(1.,.55,.099),vec3(1.),edge*edge);
}

vec3 figureLight(vec3 N,vec3 V,float key,float h,float edge) {
    // 光背两面共用莲纹，背面的刻纹更深，正面降低对比度给面部留白。
    if(finish==LIGHT) {
        vec2 q=localPos.xy-vec2(0.,54.);
        float r=length(q);
        float angle=atan(q.y,q.x+1.e-5);
        float ray=.5+.5*cos(angle*32.);
        float ridge=abs(r-30.-6.*cos(8.*angle));
        float line=1.-smoothstep(.09,.52,ridge);
        float strength=localPos.z < -27. ? 1. : .32;
        return mix(vec3(1.,.815,.55),vec3(1.,.936,.774),smoothstep(0.,40.,r))
            +strength*(.035*ray+line*.13)*vec3(0.,1.,1.2)
            -vec3(.0,.12,.18)*smoothstep(37.,43.,r);
    }
    vec3 R=reflect(-V,N);
    if(finish==METAL) return displayColor(polishedGold(R,edge,h));

    bool guanyin=action.x==9.;
    bool skin=finish==FACE || finish==SKIN;
    vec3 albedo=base;
    if(finish==FACE && localPos.z>6.)
        albedo=guanyin ? complexion(base,localPos.xy) : cherubFace(localPos.xy,action.x==11.);

    float wrap=skin?.56:(finish==FEATHER?.24:.09);
    float direct=max(0.,(key+wrap)/(1.+wrap));
    float fill=max(dot(N,normalize(vec3(.92,.24,.36))),0.);
    vec3 sky=mix(vec3(.334,.264,.347),vec3(.31,.34,.48),.5+.5*N.y);
    vec3 irradiance=sky+vec3(.31,.285,.305)*fill+vec3(.98,.925,.825)*direct;
    vec3 light=pow(albedo,vec3(2.2))*irradiance;
    float gloss=finish==GLOSS?.94:(skin?.13:.18);
    if(skin) {
        light=light*vec3(.926,.837,.82)+vec3(.14,.049,.035)*albedo*(1.-direct);
        if(finish==FACE) {
            float shadow=guanyin?smoothstep(48.,57.,localPos.y):smoothstep(4.,17.,localPos.y);
            light*=1.-vec3(.28,.37,.45)*shadow;
        }
    } else if(finish==HAIR) {
        gloss=.32;
        light=light*vec3(1.,.887,.864)+vec3(.14,.044,.009)*albedo*(1.-direct);
    } else if(finish==GLOSS) {
        // 弧面宝石的下半部透光，主光在上半部形成小面积亮斑。
        light+=albedo*vec3(.32,.21,.16)*max(-N.y,0.)+vec3(.94,.84,.69)*smoothstep(.978,.999,h);
    } else if(finish==FEATHER) {
        // 翼根藏于躯干后方，外层飞羽较薄，逆光更通透。
        float reach=action.x==10.?abs(localPos.x)/104.:abs(localPos.x+14.)/63.;
        light*=mix(vec3(.72,.68,.72),vec3(1.04),smoothstep(.19,.94,reach));
    } else if(finish==SATIN) {
        float sheen=max(0.,dot(N,normalize(vec3(-.79,.2,.59))));
        light+=vec3(.12,.104,.085)*albedo*pow(sheen,9.);
    }
    if(finish==SKIN || finish==SATIN) {
        vec3 chin=guanyin?vec3(0.,28.,11.):(action.x==10.?vec3(0,10,5):vec3(-8,17,6));
        vec3 radius=guanyin?vec3(13,10,11):vec3(26,15,21);
        float d=length((localPos-chin)/radius);
        light*=1.-vec3(.35,.49,.55)*(1.-smoothstep(.26,1.,d));
    }
    float strip=pow(max(0.,dot(R,normalize(vec3(.86,.38,-.32)))),16.);
    light+=gloss*(.19*pow(h,19.)+.21*pow(h,80.)+.13*strip);
    light+=vec3(1.,.84,.68)*edge*(.068+.05*N.y+.08*action.y);
    return displayColor(light);
}
void main() {
    vec3 N=normalize(n);
    vec3 V=normalize(viewVector);
    vec3 L=normalize(vec3(-.5,.76,.65));
    float key=dot(N,L);
    float edge=pow(1.-min(abs(dot(N,V)),1.),2.6);
    float fill=clamp(.46+.54*key,0.,1.);
    vec3 halfDir=normalize(L+V);
    float h=clamp(dot(N,halfDir),0.,1.);
    if(action.z==0.) {
        color=vec4(figureLight(N,V,key,h,edge),1.);
        return;
    }
    vec3 lit=base*mix(vec3(.69,.56,.57),vec3(1.065,1.035,1.02),fill);
    lit+=vec3(.12,.15,.19)*max(0.,dot(N,vec3(.82,.24,.34)));
    lit+=edge*vec3(.26,.19,.09)*(.6+.4*N.y);
    lit+=(finish==GLOSS?.45:.069)*pow(h,finish==GLOSS?60.:19.);
    if(finish==METAL) {
        vec3 R=reflect(-V,N);
        lit=base*(.66+.34*key+.26*sin(R.y*8.));
        lit+=vec3(.76,.54,.26)*pow(abs(R.x),5.)+.55*vec3(1.,.79,.35)*edge;
        lit+=vec3(1.,.95,.62)*(.57*pow(h,24.)+.48*smoothstep(.7,1.,R.y));
    }
    if(finish==LIGHT) lit=base;
    color=vec4(lit,1);
}
)";

// 深度差的对向采样消除斜面自身遮蔽，在手掌、发卷、羽毛与衣褶交接处保留接触暗部。
constexpr const char* occlusionFrag=R"(#version 300 es
precision highp float;
uniform highp sampler2D depthMap;
uniform vec2 scale;
out float mask;

float horizon(vec2 uv,float z,float r) {
    float d=(z-texture(depthMap,uv).r)*572.;
    return d*inversesqrt(d*d+r*r)*(1.-smoothstep(7.,31.,abs(d)));
}
void main() {
    vec2 texels=vec2(textureSize(depthMap,0));
    vec2 uv=(2.*gl_FragCoord.xy-.5)/texels;
    float z=texture(depthMap,uv).r;
    mask=0.;
    if(z>=1.) return;
    // 对称取整后再采样，避免平坦斜面出现自遮蔽。
    float angle=2.4*(mod(floor(gl_FragCoord.x),2.)+2.*mod(floor(gl_FragCoord.y),2.));
    vec2 axis=vec2(cos(angle),sin(angle));
    for(int i=0;i<10;++i) {
        float r=.94+float(i)*.84;
        vec2 delta=round(axis*r*scale*texels)/texels;
        mask+=max(0.,horizon(uv+delta,z,r)+horizon(uv-delta,z,r)-.055);
        axis=mat2(.363,.932,-.932,.363)*axis;
    }
    mask*=.105;
}
)";

constexpr const char* finishFrag=R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D mask;
uniform sampler2D paint;
uniform vec4 stage;
uniform vec4 aura;
out vec4 color;
void main() {
    // 以亚像素偏移重建金线、弓弦和羽缘，透明像素同样按覆盖率参与合成。
    vec2 t=.24/vec2(textureSize(paint,0));
    vec4 surface=.25*(texture(paint,vUv+t)+texture(paint,vUv-t)
                     +texture(paint,vUv+vec2(t.x,-t.y))+texture(paint,vUv+vec2(-t.x,t.y)));
    if(surface.a>0.) {
        vec2 d=.71/vec2(textureSize(mask,0));
        float ao=texture(mask,vUv).r*.4;
        ao+=.15*(texture(mask,vUv+d).r+texture(mask,vUv-d).r
                +texture(mask,vUv+vec2(d.x,-d.y)).r+texture(mask,vUv+vec2(-d.x,d.y)).r);
        surface.rgb*=exp(-ao*vec3(.453,.545,.68));
    }
    color=surface;
    if(surface.a<1.) {
        vec2 p=(vUv-stage.xy)/stage.zw;
        float d=length(p);
        float q=length(vec2(p.x*.025,(p.y+99.)*.147));
        float shadow=.16*exp(-q*q);
        if (aura.w<.001) {
            color+=(1.-surface.a)*vec4(vec3(.18,.09,.14)*shadow,shadow);
            return;
        }
        float angle=atan(p.y,p.x);
        float spoke=pow(.5+.5*cos(22.*angle+.012*d),5.);
        float ring=d-70.-(1.-aura.w)*91.;
        float glow=aura.w*((.21+spoke*.50)*exp(-.00022*(d-76.)*(d-76.))
                         +.36*exp(-.3*ring*ring)+.13*exp(-.01*ring*ring));
        color+=(1.-surface.a)*vec4(aura.rgb*glow+vec3(.18,.09,.14)*shadow,glow+shadow);
    }
}
)";
} // namespace onebox::android::blessing
