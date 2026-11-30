#include "smooth.h"
#include <string.h>
#include <stdlib.h>

/* Double-buffer the visible sprite transforms, keyed by the stable embedded sprite
   pointer. The renderer walks the current tree, including its current attachments. */
enum { CAP = 4096 };
typedef struct { const Sprite *id; int32_t x,y,z; int16_t angle; } Pose;
static Pose poses[2][CAP];
static Viewport views[2];
static unsigned serial, current;
static double mix = 1.0;
static bool drawing;
static unsigned hash(const Sprite *s) { return (unsigned)(((uintptr_t)s >> 4) * 2654435761u) & (CAP-1); }
static Pose *lookup(Pose *table,const Sprite *s) {
    unsigned i=hash(s);for(unsigned n=0;n<CAP;n++,i=(i+1)&(CAP-1))if(!table[i].id||table[i].id==s)return &table[i];return NULL;
}
static void capture(void *item) { const Sprite *s=item;Pose *p=lookup(poses[current],s);if(p)*p=(Pose){s,s->x,s->y,s->z,s->angle}; }
void smooth_reset(void){memset(poses,0,sizeof poses);serial=0;current=0;drawing=false;}
void smooth_capture(const Viewport *vp){current^=1;memset(poses[current],0,sizeof poses[current]);views[current]=*vp;for(int z=0;z<SPRITE_LEVELS;z++)sprite_walk_level(z,capture);serial++;}
unsigned smooth_serial(void){return serial;}
static int32_t lerp(int32_t a,int32_t b){return (int32_t)((double)a+((double)b-a)*mix);}
bool smooth_view(double alpha,Viewport *out){if(!serial)return false;mix=alpha<0?0:alpha>1?1:alpha;if(serial<2)mix=1;*out=views[current];const Viewport *p=&views[current^1];if(abs(out->x-p->x)>128||abs(out->y-p->y)>128)mix=1;if(mix<1){out->x=lerp(p->x,out->x);out->y=lerp(p->y,out->y);out->height=lerp(p->height,out->height);out->scale=lerp(p->scale,out->scale);out->zoom=lerp(p->zoom,out->zoom);}drawing=true;return true;}
const Sprite *smooth_sprite(const Sprite *s,Sprite *copy){if(!drawing||mix>=1||serial<2)return s;Pose *a=lookup(poses[current^1],s),*b=lookup(poses[current],s);if(!a||!b||a->id!=s||b->id!=s)return s;if(llabs((long long)b->x-a->x)>64LL*65536||llabs((long long)b->y-a->y)>64LL*65536||llabs((long long)b->z-a->z)>64LL*65536)return s;*copy=*s;copy->x=lerp(a->x,b->x);copy->y=lerp(a->y,b->y);copy->z=lerp(a->z,b->z);int delta=((b->angle-a->angle+512)&1023)-512;copy->angle=(int16_t)((a->angle+(int)(delta*mix))&1023);return copy;}
void smooth_end(void){drawing=false;}
