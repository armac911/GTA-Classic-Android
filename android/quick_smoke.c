/* Exercise the same app-level restart and deterministic input reconstruction used by quick load. */
#include "app.h"
#include "platform.h"
#include "vfs_host.h"
#include "vfs.h"
#include "direction.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
static int section=1,head=-1,tick,wide=1040;
int android_modern_heading(void){return head;}
int android_vehicle_heading(void){return -2;}
int android_vehicle_reverse(int car,int body,int target){return 0;}
void plat_log(const char *s){puts(s);}
uint32_t plat_pad(int p){return 0;}
bool plat_keys(uint8_t k[KEY_COUNT]){memset(k,0,KEY_COUNT);if(tick>=70&&tick<72)k[0x39]=1;return true;}
int plat_key_presses(uint16_t *k,int cap){return 0;}
bool plat_param(const char *n,char *s,size_t cap){if(!strcmp(n,"mission")){snprintf(s,cap,"%d",section);return true;}if(!strcmp(n,"game_width")){snprintf(s,cap,"%d",wide);return true;}return false;}
void plat_set_frame_rate(double h){}
void plat_present(const uint32_t *p,int w,int h){}
uint8_t *plat_load_user_file(const char *n,size_t *s){return NULL;}
bool plat_save_user_file(const char *n,const void *p,size_t s){return true;}
static bool run(void){float a[630];for(tick=0;tick<210;tick++){head=tick<60?512:tick<120?768:tick<180?0:-1;if(tick==90)app_cheat(2);if(!app_frame()||app_mission_section()!=section)return false;app_audio(a,315);}return true;}
int main(int argc,char **argv){if(argc<3)return 2;section=atoi(argv[2]);if(argc>3)wide=atoi(argv[3]);if(!vfs_mount_path(argv[1])||!app_init())return 1;float a[630];app_audio(a,315);if(!run())return 1;unsigned long long end=app_checkpoint_hash();if(!app_restart_mission())return 1;app_audio(a,315);if(!run())return 1;unsigned long long end2=app_checkpoint_hash();printf("Mission %d: final %llx / %llx — %s\n",section,end,end2,end==end2?"PASS":"FAIL");app_exit();vfs_unmount();return end==end2?0:1;}
