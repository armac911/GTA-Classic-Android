/* Desktop smoke test for the same portable core, using the original cabinet files. */
#include "app.h"
#include "platform.h"
#include "vfs_host.h"
#include "vfs.h"
#include <stdio.h>
#include <string.h>
#include <stdlib.h>
#include "game/player.h"
#include "game/ped.h"
#include "direction.h"
static int frame, draws, mission,scale=1,heading=-2,max_width,max_height,smooth,vehicle=-2,game_width=640,edge_left,edge_right;
int android_modern_heading(void){return heading;}
int android_vehicle_heading(void){return vehicle;}
int android_vehicle_reverse(int car_id,int body,int target){(void)car_id;(void)body;(void)target;return 0;}
void plat_log(const char *s){puts(s);}
uint32_t plat_pad(int p){return 0;}
bool plat_keys(uint8_t k[KEY_COUNT]){memset(k,0,KEY_COUNT);return true;}
int plat_key_presses(uint16_t *k,int cap){return 0;}
bool plat_param(const char *n,char *s,size_t cap){if(!strcmp(n,"intro")){snprintf(s,cap,"0");return true;}if(mission&&!strcmp(n,"mission")){snprintf(s,cap,"%d",mission);return true;}if(!strcmp(n,"hires")){snprintf(s,cap,"%d",scale);return true;}if(!strcmp(n,"smooth")){snprintf(s,cap,"%d",smooth);return true;}if(!strcmp(n,"game_width")){snprintf(s,cap,"%d",game_width);return true;}return false;}
void plat_set_frame_rate(double h){}
void plat_present(const uint32_t *p,int w,int h){if(p&&w>0&&h>0){draws++;if(w>max_width)max_width=w;if(h>max_height)max_height=h;edge_left=edge_right=0;for(int y=h/8;y<h*7/8;y+=2){if(p[(size_t)y*w+w/20]&0xffffff)edge_left++;if(p[(size_t)y*w+w-w/20-1]&0xffffff)edge_right++;}}}
uint8_t *plat_load_user_file(const char *n,size_t *s){return NULL;}
bool plat_save_user_file(const char *n,const void *p,size_t s){return true;}
int main(int argc,char **argv){if(argc<2)return 2;mission=argc>2&&strcmp(argv[2],"front")!=0;if(argc>3)scale=atoi(argv[3]);if(argc>4)heading=atoi(argv[4]);if(argc>5)smooth=atoi(argv[5]);if(argc>6)game_width=atoi(argv[6]);if(!vfs_mount_path(argv[1])||!app_init())return 1;float a[2048];int32_t startx=0,starty=0;int startangle=0,finalangle=0;bool moved=false,viewport_ok=true;if(mission){Ped *p=ped_get(g_players[g_player_local].ped);startx=p->spr.x;starty=p->spr.y;startangle=p->spr.angle;printf("Spawn state=%d action=%d car=%d angle=%d\n",p->state,p->u7c,p->car,p->spr.angle);}int display=0,serial=0,last=0;for(frame=0;frame<150;frame++){if(!app_frame())return 1;app_audio(a,315);if(app_smooth_active()){int s=app_smooth_serial();if(s!=serial){serial=s;last=frame;}display+=60;if(display>=70){display-=70;app_smooth_present((frame-last)/3.0);}}}if(mission){Ped *p=ped_get(g_players[g_player_local].ped);finalangle=p->spr.angle;moved=p->spr.x!=startx||p->spr.y!=starty;printf("Movement dx=%d dy=%d initial heading=%d final heading=%d\n",(p->spr.x-startx)/65536,(p->spr.y-starty)/65536,startangle,finalangle);printf("Logic pose %d %d %d %d\n",p->spr.x,p->spr.y,p->spr.z,p->spr.angle);Viewport *v=&g_players[g_player_local].vp;printf("Viewport %dx%d scale=%d zoom=%d squash=%d; edge samples L=%d R=%d\n",v->w,v->h,v->scale,v->zoom,v->squash,edge_left,edge_right);viewport_ok=v->w==game_width&&v->h==480&&v->scale==640*v->zoom/320&&!v->squash&&edge_left>0&&edge_right>0;}app_exit();vfs_unmount();printf("%s: %s, %d frames presented (%dx%d)\n",viewport_ok?"PASS":"FAIL",mission?"Liberty City":"frontend",draws,max_width,max_height);return draws&&max_width==(mission?game_width:640)*scale&&max_height==480*scale&&viewport_ok&&(!mission||heading<0||(moved&&finalangle==heading))?0:1;}
