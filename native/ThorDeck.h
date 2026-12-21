#pragma once
#include <atomic>
#include <string>
#include <string_view>
#include <vector>
#include <cstdlib>

namespace gm::thor {
inline std::atomic<int> epoch{0}, width{0}, shown{0}, volume{100};
inline std::atomic<bool> smooth{false};
enum Mode { Normal, Title, Pause, Cameras, Desk, Prompt, Guard, Sky, Navigation };
struct Frame {
    int w=0, mode=Normal, active=-1, sky=-1, map=-1, button=-1;
    bool guard=false, setup=false, office=false, title=false, monitor=false, cameras=false, composing=false;
    struct Site { int x,y; bool lit; std::string text; };
    std::vector<Site> sites;
    std::vector<std::string> rows, tabs;
    std::string location, prompt;

    void sprite(int id, std::string_view name, double sub, double x, double y, double alpha) {
        if (composing || !w) return;
        if (title && name=="sTitleTex_Skybox") sky=id;
        if (!office) return;
        if (name=="sMonitorScreen") monitor=y>179 && y<181 && alpha<.01;
        if (name=="sCameraUI") map=id;
        if (name=="sCamButtonWide" && x==644 && y==306) cameras=int(sub)==1;
        if (name=="sCamButton" && x>=640 && x<880 && y>=48 && y<300) {
            button=id;
            sites.push_back({int(x)-640,int(y),int(sub)==1,{}});
        }
    }

    bool text(int font, int align, double x, double y, double a, const std::string& label) {
        if (composing || !w || label.empty()) return false;
        if (office && font==0 && align==0) {
            if (x==732 && y==25) location=label;
            if (x>=649 && x<880 && y==307) tabs.push_back(label);
            if (label.rfind("CAM ",0)==0)
                for (auto& s:sites) if (x==s.x+645 && y==s.y+1) s.text=label;
        }
        if (title && font==2 && align==1 && x==460 && y>=280 && y<=300 && a>.9)
            prompt=label;
        if (title && font==2 && ((align==0 && x==16 && y>=0 && y<60) ||
                (align==2 && x>=560 && x<=638))) setup=true;
        if ((!title && !office) || font!=2 || align!=2 || x<560 || x>638) return false;
        if (rows.empty()) {
            guard=title && label=="Jeremy";
            if (!guard && label!=(title?"New Game":"Resume")) return false;
        }
        if (guard && rows.size()>=3) return false;
        if (!rows.empty() && rows.back()=="Quit Game") return false;
        if (a>.95) active=int(rows.size());
        rows.push_back(label);
        // Only remove a known list after the attached view has painted it.
        return shown.load()==(guard?Guard:title?Title:Pause);
    }
};
inline Frame frame;
inline std::vector<unsigned char> pixels;
inline std::vector<int> hit;
inline bool pending=false;
inline int previous=Normal;
inline void begin(std::string_view room) {
    frame={};
    pending=false;
#ifndef __ANDROID__
    if (auto value=std::getenv("THOR_WIDTH")) width=std::atoi(value);
#endif
    frame.w=width.load();
    frame.title=room=="TitleScreenMap";
    frame.office=room=="Office";
}
}
