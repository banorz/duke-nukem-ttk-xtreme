// Room reverb: the game sounds take the echo of the place Duke stands in.
// The original never turns the console's reverb on (SPU control bit 7 and
// the per-voice reverb bits stay 0 in every level), so its sounds are dry
// everywhere. Presentation only, host side: a reverb on the 24 voices (never
// the CD music), set here once a game tick from Duke's room:
//   - open to the sky (under six floor cells in ten have a ceiling): a
//     faint, short echo;
//   - roofed: longer and louder the larger the room (its floor grid and
//     its height, from the room's own vertices), brighter between grey
//     walls, longer under the level's ground;
//   - under water: a long dull echo and the direct sound muffled.
// The runtime glides between settings and lets the echo die when the ticks
// stop (pause, menus, movies).
extern "C" void spu_set_room_reverb(float wet,float feedback,float damp,float muffle);
extern "C" uint16_t gpu_vram_peek(int x,int y);
struct RoomEcho {uint32_t key[5];bool set=false,roofed=false;float size=0,cover=0,sat=0,lum=0,paint=0,blue=0;int depth=0;};
// What the room is made of, from its faces' textures. Every world texture is
// 4-bit (note 617, 1.8), so a face's colour is taken as the mean of its 16
// palette entries: the room's mean colour (lum), how grey it is (sat: 0 grey)
// and how cold (blue minus red). paint: the mean painted light of its
// vertices (0.5 neutral).
static void room_reverb_surface(uint32_t rec,RoomEcho& e) {
    e.sat=e.lum=e.blue=0;e.paint=0.5f;
    const uint32_t table=psx_mod_read_word(0x800d67a8u+0x58);
    const uint32_t list=psx_mod_read_word(rec+0x40);const unsigned pieces=psx_mod_read_byte(rec+0x32);
    if(!pieces || pieces>16 || !shade_ram(list) || !shade_ram(table)) return;
    double rgb[3]={0,0,0},sat=0,paint=0;unsigned faces_n=0,verts_n=0;
    for(unsigned i=0;i<pieces;++i) {
        const uint32_t mesh=psx_mod_read_word(list+4*i);if(!shade_ram(mesh)) continue;
        const unsigned count=psx_mod_read_half(mesh+0x14);if(!count || count>256) continue;
        for(unsigned v=0;v<count;++v) {const uint32_t c=psx_mod_read_word(mesh+0x1c+8*v+4);paint+=((c&0xff)+((c>>8)&0xff)+((c>>16)&0xff))/765.0;++verts_n;}
        uint32_t g=mesh+psx_mod_read_word(mesh+0x18);
        for(int guard=0;guard<64 && shade_ram(g);++guard) {
            const uint32_t head=psx_mod_read_word(g);const unsigned type=head&0xffff,n=head>>16;
            if((type!=0x60 && type!=0x61) || n>4096) break;
            for(unsigned f=0;f<n && shade_ram(g+4+8*f);++f) {
                const int entry=(int16_t)psx_mod_read_half(g+4+8*f+4);
                if(entry<0 || entry>8192 || !shade_ram((table+12*entry)&~3u)) continue;
                const uint16_t clut=psx_mod_read_half(table+12*entry+2),page=psx_mod_read_half(table+12*entry+6);
                if(page&0x200) continue;   // animated: the clut field is an index
                const int cx=(clut&0x3f)*16,cy=(clut>>6)&0x1ff;
                double c[3]={0,0,0};unsigned used=0;
                for(int k=0;k<16;++k) {
                    const uint16_t px=gpu_vram_peek(cx+k,cy);if(!px) continue;
                    c[0]+=px&31;c[1]+=(px>>5)&31;c[2]+=(px>>10)&31;++used;
                }
                if(!used) continue;
                for(double& v:c) v/=31.0*used;
                const double mx=std::max({c[0],c[1],c[2]}),mn=std::min({c[0],c[1],c[2]});
                for(int k=0;k<3;++k) rgb[k]+=c[k];
                sat+=mx>0.02?(mx-mn)/mx:0;++faces_n;
            }
            g+=4+8*n;
        }
    }
    if(verts_n) e.paint=(float)(paint/verts_n);
    if(!faces_n) return;
    e.lum=(float)((0.299*rgb[0]+0.587*rgb[1]+0.114*rgb[2])/faces_n);e.sat=(float)(sat/faces_n);e.blue=(float)((rgb[2]-rgb[0])/faces_n);
}
static RoomEcho room_echo;
// The share of the room's floor cells that have a ceiling over them, and the
// room's size. roofed_room.h's test wants every cell covered (it guards a
// drawing rule); a hall with a skylight or an open pool still sounds like a
// hall, so here six cells in ten are enough.
static void room_reverb_measure(uint32_t rec) {
    RoomEcho& e=room_echo;e.roofed=false;e.size=0;e.cover=0;
    const uint32_t list=psx_mod_read_word(rec+0x40);const unsigned pieces=psx_mod_read_byte(rec+0x32);
    if(!pieces || pieces>16 || !shade_ram(list)) return;
    static int floor[32][32],ceiling[32][32];
    for(auto& row:floor) for(int& v:row) v=INT_MAX;
    for(auto& row:ceiling) for(int& v:row) v=INT_MAX;
    int lo[3]={255,255,255},hi[3]={0,0,0};
    for(unsigned i=0;i<pieces;++i) {
        const uint32_t mesh=psx_mod_read_word(list+4*i);if(!shade_ram(mesh)) continue;
        const unsigned count=psx_mod_read_half(mesh+0x14);if(!count || count>256) continue;
        for(unsigned v=0;v<count;++v) {
            const uint32_t w=psx_mod_read_word(mesh+0x1c+8*v);
            for(int k=0;k<3;++k) {const int c=(w>>(8*k))&0xff;lo[k]=std::min(lo[k],c);hi[k]=std::max(hi[k],c);}
        }
        uint32_t g=mesh+psx_mod_read_word(mesh+0x18);
        for(int guard=0;guard<64 && shade_ram(g);++guard) {
            const uint32_t head=psx_mod_read_word(g);const unsigned type=head&0xffff,faces=head>>16;
            if((type!=0x60 && type!=0x61) || faces>4096) break;
            const unsigned n=type==0x61?4:3;
            for(unsigned f=0;f<faces && shade_ram(g+4+8*f);++f) {
                int x[4],y[4],z[4];bool ok=true;
                for(unsigned k=0;k<n;++k) {
                    const unsigned idx=psx_mod_read_byte(g+4+8*f+k);if(idx>=count) {ok=false;break;}
                    const uint32_t w=psx_mod_read_word(mesh+0x1c+8*idx);
                    x[k]=w&0xff;y[k]=w>>8&0xff;z[k]=w>>16&0xff;if(x[k]>31 || z[k]>31) ok=false;
                }
                if(!ok) continue;
                // The y part of the normal: above 0 a floor, below 0 a ceiling (roofed_room.h).
                const auto up=[&](unsigned a,unsigned b,unsigned c) {return (z[b]-z[a])*(x[c]-x[a])-(x[b]-x[a])*(z[c]-z[a]);};
                int facing=up(0,1,2);if(!facing && n==4) facing=up(1,2,3);
                if(!facing) continue;
                int x0=x[0],x1=x[0],z0=z[0],z1=z[0],height=0;
                for(unsigned k=0;k<n;++k) {x0=std::min(x0,x[k]);x1=std::max(x1,x[k]);z0=std::min(z0,z[k]);z1=std::max(z1,z[k]);height+=y[k]*int(12/n);}
                auto& top=facing>0?floor:ceiling;
                for(int cx=x0;cx<x1;++cx) for(int cz=z0;cz<z1;++cz) if(height<top[cx][cz]) top[cx][cz]=height;
            }
            g+=4+8*faces;
        }
    }
    if(hi[0]<lo[0]) return;
    unsigned cells=0,covered=0;double level=0;
    for(int cx=0;cx<32;++cx) for(int cz=0;cz<32;++cz) if(floor[cx][cz]!=INT_MAX) {++cells;covered+=ceiling[cx][cz]<floor[cx][cz];level+=floor[cx][cz];}
    // The mean height of the floor in world units (y grows downward).
    e.depth=(int32_t)psx_mod_read_word(rec+4)+(cells?(int)(level/cells*128.0/12.0):0);
    e.cover=cells?(float)covered/cells:0;e.roofed=e.cover>=0.6f;
    // Grid cells are 1024 units wide and height steps 128: both in cells.
    const double side=std::sqrt(double(std::max(1u,cells))),tall=(hi[1]-lo[1])/8.0;
    e.size=(float)std::clamp(std::max((side-3.0)/14.0,(tall-2.0)/8.0),0.0,1.0);
    room_reverb_surface(rec,e);
}
// The level's ground: the median floor height of its rooms open to the sky,
// when it has at least three (a level that is all indoors has no ground to
// be under). Once a level; with log (developer) every room is printed.
static bool room_ground_known=false;static int room_ground=0;
static void room_reverb_level(uint32_t table,uint32_t rooms,uint32_t level,bool log) {
    const RoomEcho keep=room_echo;std::vector<int> open;
    for(unsigned r=0;r<rooms;++r) {
        room_reverb_measure(table+88*r);const RoomEcho& e=room_echo;
        if(e.cover<0.3f && e.size>0) open.push_back(e.depth);
        if(log) std::fprintf(stderr,"[TTK echo] L%u room %u: cover %.2f size %.2f sat %.2f lum %.2f blue %+.2f paint %.2f y %d\n",level,r,e.cover,e.size,e.sat,e.lum,e.blue,e.paint,e.depth);
    }
    room_ground_known=open.size()>=3;
    if(room_ground_known) {std::sort(open.begin(),open.end());room_ground=open[open.size()/2];}
    room_echo=keep;
}
static void room_reverb_tick() {
    // The room is measured and the sound set by the game alone: a redraw
    // worker shares room_echo and the sound chip, and must leave both.
    if(psx_rl_worker) return;
    // SOUND > REVERB (DNTTK_ROOM_REVERB, read live): off or 0 leaves the
    // sounds dry, as the original; log (developer) prints each new room.
    const char* set=ttk_live_env("DNTTK_ROOM_REVERB");
    const int mode=!set?1:(!std::strcmp(set,"0") || !std::strcmp(set,"off"))?0:!std::strcmp(set,"log")?2:1;
    if(!mode || !input_modernized() || !identity()) return;
    const uint32_t table=psx_mod_read_word(0x800da454),rooms=psx_mod_read_word(0x800da47c);
    const unsigned room=psx_mod_read_byte(player+0x2e);
    if(!shade_ram(table) || rooms>256 || room>=rooms || table>0x801fff00u-88*rooms) return;
    const uint32_t rec=table+88*room;
    const uint32_t key[5]={table,rooms,room,psx_mod_read_word(0x800be570),(uint32_t)psx_mod_savestate_loads()};
    RoomEcho& e=room_echo;
    {static uint32_t seen[3]={~0u,0,0};const uint32_t now[3]={key[3],table,key[4]};
     if(std::memcmp(seen,now,sizeof now)) {std::memcpy(seen,now,sizeof now);room_reverb_level(table,rooms,key[3],mode==2);e.set=false;}}
    if(!e.set || std::memcmp(e.key,key,sizeof key)) {
        std::memcpy(e.key,key,sizeof key);e.set=true;room_reverb_measure(rec);
        if(mode==2) std::fprintf(stderr,"[TTK echo] level %u room %u: %s (ceiling over %.0f%% of the floor), size %.2f, grey %.2f, %d under the ground\n",key[3],room,e.roofed?"roofed":"open",e.cover*100,e.size,
            std::clamp((0.30f-e.sat)/0.18f,0.0f,1.0f),room_ground_known?e.depth-room_ground:0);
    }
    const float s=e.size;
    // Hard, cold walls (stone, concrete, metal: textures near grey) keep the
    // echo long and bright; wood, carpet and paint (coloured) dull it. A
    // roofed room well under the level's ground (sewer, subway, cellar) rings
    // longer and louder still.
    const float hard=std::clamp((0.30f-e.sat)/0.18f,0.0f,1.0f);
    const float under=room_ground_known?std::clamp((e.depth-room_ground-1500)/1500.0f,0.0f,1.0f):0.0f;
    if(water_submerged_early()) spu_set_room_reverb(0.22f,0.86f,0.60f,0.85f);
    else if(e.roofed) spu_set_room_reverb(std::min(0.30f,0.10f+0.14f*s+0.05f*hard+0.06f*under),std::min(0.92f,0.74f+0.14f*s+0.03f*hard+0.05f*under),
        std::max(0.06f,0.35f-0.15f*s-0.12f*hard),0.0f);
    else spu_set_room_reverb(0.05f+0.04f*(1.0f-s),0.70f,0.50f,0.0f);
}
