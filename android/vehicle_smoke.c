/* Headless test of the directional driving adapter with the real GTA physics. */
#include "app.h"
#include "platform.h"
#include "vfs_host.h"
#include "vfs.h"
#include "game/car.h"
#include "game/carphys.h"
#include "game/player.h"
#include "game/ped.h"
#include "game/gmath.h"
#include "direction.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
static int desired=-2,reverse;
int android_modern_heading(void){return -2;}
int android_vehicle_heading(void){return desired;}
int android_vehicle_reverse(int car_id,int body,int target){(void)car_id;return reverse;}
void plat_log(const char *s){puts(s);}
uint32_t plat_pad(int p){return 0;}
bool plat_keys(uint8_t k[KEY_COUNT]){memset(k,0,KEY_COUNT);return true;}
int plat_key_presses(uint16_t *k,int cap){return 0;}
bool plat_param(const char *n,char *s,size_t cap){if(!strcmp(n,"mission")){snprintf(s,cap,"1");return true;}return false;}
void plat_set_frame_rate(double h){}
void plat_present(const uint32_t *p,int w,int h){}
uint8_t *plat_load_user_file(const char *n,size_t *s){return NULL;}
bool plat_save_user_file(const char *n,const void *p,size_t s){return true;}
static int delta(int a,int b){return ((a-b+512)&1023)-512;}
int main(int argc,char **argv){if(argc<3||!vfs_mount_path(argv[1])||!app_init())return 2;
    Player *pl=&g_players[g_player_local];Ped *p=ped_get(pl->ped);int n=p->car;if(n<0||n>=CAR_MAX)return 2;Car *c=car_get(n);
    c->driver=pl->ped;p->car=n;p->state=7;c->unk88=1;pl->ctl_kind=PLAYER_IN_CAR;pl->ctl_id=n;pl->view_kind=CAM_TARGET_CAR;pl->view_id=n;car_set_physics_control(n);carphys_begin(n);
    int start=c->spr.angle,offset=atoi(argv[2]);reverse=argc>3?atoi(argv[3]):0;desired=(start+offset+(reverse?512:0))&1023;int target=(desired+(reverse?512:0))&1023;float a[2048];int best=abs(offset);int32_t x=c->spr.x,y=c->spr.y;bool gear_ok=false;
    for(int i=0;i<90;i++){if(!app_frame())return 1;app_audio(a,315);int d=abs(delta(target,c->spr.angle));if(d<best)best=d;if(c->gear==(reverse?-1:1))gear_ok=true;}
    int64_t travel=((int64_t)c->spr.x-x)*math_sin(desired)+((int64_t)c->spr.y-y)*math_cos(desired);
    printf("Vehicle reverse=%d heading start=%d travel target=%d body target=%d end=%d closest error=%d initial error=%d speed=%d dx=%d dy=%d gear=%d travel=%s\n",reverse,start,desired,target,c->spr.angle,best,abs(offset),c->speed,(c->spr.x-x)/65536,(c->spr.y-y)/65536,gear_ok,travel>0?"correct":"incorrect");
    int pass=gear_ok&&travel>0&&(offset==0||best<abs(offset));app_exit();vfs_unmount();return pass?0:1;}
