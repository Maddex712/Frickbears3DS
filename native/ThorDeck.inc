// Included at the end of Graphics::drawFrame, after all game draws have flushed.
// No GameMaker surface ids, instance state, or textures are replaced.
{
    using namespace thor;
    auto& d=thor::frame;
    int W=d.w;
    if (W<320 || W>800) { previous=Normal; return; }
    if (d.guard && d.active>=0 && d.rows.size()==3 && d.rows.back()=="Vanessa")
        d.mode=Guard;
    else if (d.active>=0 && d.rows.size()<=7 && d.rows.back()=="Quit Game")
        d.mode=d.office?Pause:Title;
    else if (d.office && d.monitor && d.cameras && d.map>=0 && d.sites.size()==8 &&
             d.tabs.size()==4 && std::all_of(d.sites.begin(),d.sites.end(),[](const auto& s){return !s.text.empty();}))
        d.mode=Cameras;
    else if (d.office && d.rows.empty()) d.mode=Desk;
    else if (d.title && !d.prompt.empty()) d.mode=Prompt;
    else if (d.title && d.setup) d.mode=Navigation;
    else if (d.title && d.sky>=0) d.mode=Sky;
    static int lastWidth=0, lastChoice=-1;
    static std::string lastLabel;
    int choice=d.active;
    for (auto& s:d.sites) if (s.lit && d.mode==Cameras) choice=s.x+640*s.y;
    std::string label=d.location;
    for (auto& s:d.rows) label+=s;
    if (d.mode==Desk) label.clear();
    static int generation=-1;
    int now=epoch.load();
    bool dirty=generation!=now || previous!=d.mode || W!=lastWidth || choice!=lastChoice || label!=lastLabel;
#ifndef __ANDROID__
    const char* dump=std::getenv("THOR_SHOTS");
    bool capture=dump && (","+std::string(dump)+",").find(","+std::to_string(rt_.stepCount)+",")!=std::string::npos;
    dirty|=capture;
#endif
    bool rainy=d.mode==Title || d.mode==Prompt || d.mode==Guard || d.mode==Sky || d.mode==Navigation;
    if (!dirty && !rainy) return;
    if (!dirty && rt_.stepCount%2) return;
    previous=d.mode; lastWidth=W; lastChoice=choice; lastLabel=label;
    generation=now;
    pending=true;
    hit={d.mode,d.active,W};
    if (d.mode==Normal) return;
    auto state=currentState();
    auto gpu=gpuState();
    int oldFont=font, oldH=halign, oldV=valign, oldShader=currentShader();
    d.composing=true;
    if (thorTarget_>=0 && r_.targetWidth(thorTarget_)!=W) {
        r_.deleteTarget(thorTarget_);
        thorTarget_=-1;
    }
    if (thorTarget_<0) thorTarget_=r_.createTarget(W,360);
    if (!r_.targetExists(thorTarget_)) {
        hit[0]=Normal; previous=Normal; restoreState(state); return;
    }
    bindAndSetup(thorTarget_,W,360);
    shaderReset();
    setZTest(false); setZWrite(false); setCullMode(0);
    setAlphaTest(false); setAlphaBlend(true); setFog(false,0); setBlendMode(0);
    setBlendEquation(0x8006,0x8006); setColorWrite(true,true,true,true); setTexFilter(false);
    constexpr int white=0xffffff, silver=0xc0c0c0, shadow=0x707070, red=0x1515ea;
    r_.clear((d.mode==Desk || d.mode==Cameras)?silver:0,1);
    halign=valign=1;
    auto rect=[&](double l,double t,double r,double b,int c,double a=1.0){
        drawRect(l,t,r,b,false,c,c,c,c,a);
    };
    auto txt=[&](double x,double y,const std::string& s,int c,double size,double available){
        double k=std::min(size,available/std::max(1.,stringWidth(s)));
        drawText(x,y,s,-1,-1,k,k,0,c,c,c,c,1);
    };
    // Each visible control carries the actual rectangle and its keyboard or mouse action.
    auto target=[&](int l,int t,int r,int b,int key,int x=0,int y=0){
        hit.insert(hit.end(),{l,t,r,b,key,x,y});
    };
    auto bevel=[&](int l,int t,int r,int b,int fill,bool inset){
        rect(l,t,r,b,inset?white:0);
        rect(l,t,r-2,b-2,inset?0:white);
        rect(l+2,t+2,r-2,b-2,inset?white:shadow);
        rect(l+2,t+2,r-4,b-4,fill);
    };
    if (rainy || d.mode==Pause) {
        font=2;
        if (d.mode!=Pause) {
            if (d.sky>=0) {
                double k=std::max(W,360)/256.;
                drawSpritePart(d.sky,0,0,0,256,256,0,0,k,k,white,.55);
            }
            for (int i=0;i<W/12;i++) {
                int y=(i*137+int(rt_.stepCount%380)*(5+i%4))%380-20;
                int x=(i*97+y/5+W)%W;
                drawLine(x,y,x+2,y+9+i%9,1,white,white,.12+i%5*.055);
            }
        }
        if (d.mode==Navigation) {
            const char* labels[]={"Up","Down","Back","Select"};
            const int keys[]={51,47,111,62};
            for(int i=0;i<4;i++) {
                int col=i%2, row=i/2;
                int x=col*W/2, y=70+row*110;
                txt(x+W/4,y+55,labels[i],i==3?white:0xbababa,1.35,W/2-20);
                target(x,y,x+W/2,y+110,keys[i]);
            }
            rect(28,179,W-28,181,red,.5);
            rect(W/2-1,70,W/2+1,290,red,.5);
        } else if (d.mode==Prompt) {
            // The prompt stays upstairs. The entire lower sky acts as Space.
            target(0,0,W,360,62);
        } else if (d.mode!=Sky) {
            int n=int(d.rows.size()), pitch=std::min(66,336/n), top=(360-pitch*n)/2;
            if (d.mode==Guard) {
                top=36;
                rect(36,257,W-36,258,red,.5);
                txt(W/2,301,"Back",0xbbbbbb,1.,W-64);
                target(0,266,W,336,111);
            }
            int span=std::min(W-36,456);
            for (int i=0;i<n;i++) {
                int t=top+i*pitch, cy=t+pitch/2;
                bool on=i==d.active;
                if (on) {
                    rect(0,t,W,t+pitch,0x0b081f,.72);
                    rect(0,t,W,t+1,red,.58);
                    rect(0,t+pitch-1,W,t+pitch,red,.58);
                    for(int sign:{-1,1}) {
                        int x=(W+sign*span)/2;
                        drawLine(x,cy-7,x-sign*8,cy,3,red,red,1);
                        drawLine(x,cy+7,x-sign*8,cy,3,red,red,1);
                    }
                }
                txt(W/2,cy,d.rows[i],on?white:0xaaaaaa,on?1.22:1.,span-38);
                target(0,t,W,t+pitch,1000+i);
            }
        }
    } else {
        font=0;
        int edge=8;
        if (d.mode==Cameras) {
            int side=std::min(236,W-252), mw=W-side-18;
            double k=std::min(mw/240.,262./252);
            int left=(mw-int(240*k))/2+6;
            bevel(5,5,W-5,39,0xe8e8e8,true);
            rect(15,16,25,26,red);
            txt(W/2,21,d.location,white,1.5,W-80);
            // Redraw the original map region, then its live buttons above the floor plan.
            drawSpritePart(d.map,0,0,48,240,252,left,40,k,k,white,1);
            for (auto& s:d.sites) {
                int cx=left+int((s.x+24)*k), cy=40+int((s.y-48+11)*k);
                bevel(cx-29,cy-16,cx+29,cy+16,s.lit?0x60baff:0xededed,s.lit);
                txt(cx,cy,s.text,white,1.12,49);
                target(cx-30,cy-19,cx+30,cy+19,0,s.x+24,s.y+11);
            }
            const char* labels[]={"Monitor","Light","Fan","Pause"};
            const int keys[]={47,54,52,111};
            for (int i=0;i<4;i++) {
                int t=45+65*i, l=W-side-6;
                bevel(l,t,W-6,t+59,silver,false);
                txt((l+W-6)/2,t+29,labels[i],0,1.5,side-12);
                target(l,t,W-6,t+59,keys[i]);
            }
            for (int i=0;i<4;i++) {
                int l=5+(W-8)*i/4, r=2+(W-8)*(i+1)/4;
                bevel(l,308,r,355,i? silver:0x60baff,!i);
                txt((l+r)/2,331,d.tabs[i],i?0:white,1.4,r-l-8);
                target(l,308,r,355,0,33+58*i,317);
            }
        } else {
            bevel(edge,edge,W-edge,194,0x151515,true);
            for(int x=W/2%24+12;x<W-12;x+=24) rect(x,13,x+1,189,0x292929);
            for(int y=28;y<190;y+=24) rect(12,y,W-12,y+1,0x292929);
            target(12,12,W-12,190,-1);
            const char* labels[]={"L Door","Mask","Monitor","Light","R Door","Fan","L Click","R Click","Space","Pause"};
            const int keys[]={29,51,47,54,32,52,-2,-3,62,111};
            for (int i=0;i<10;i++) {
                int t=200+78*(i/5),l=7+(W-10)*(i%5)/5,r=3+(W-10)*(i%5+1)/5;
                bevel(l,t,r,t+74,silver,false);
                if(i<5) {
                    rect(l+7,t+8,r-8,t+16,shadow);
                    rect(l+8,t+9,r-9,t+15,i==0||i==4?red:0x212121);
                }
                txt((l+r)/2,t+(i<5?42:36),labels[i],0,1.6,r-l-10);
                target(l,t,r,t+74,keys[i]);
            }
        }
    }
    r_.flush();
    pixels.resize(W*360*4);
    r_.readPixels(0,0,W,360,pixels.data());
    restoreState(state); setGpuState(gpu);
    if (oldShader>=0) shaderSet(oldShader);
    font=oldFont; halign=oldH; valign=oldV;
#ifndef __ANDROID__
    if (capture) {
        auto stem="lower_"+std::to_string(rt_.stepCount)+"_"+std::to_string(W);
        writePng(stem+".png",pixels.data(),W,360);
        if (auto* f=fopen((stem+".txt").c_str(),"w")) {
            for (int i:hit) fprintf(f,"%d ",i);
            fclose(f);
        }
    }
    shown=d.mode;
#endif
}
