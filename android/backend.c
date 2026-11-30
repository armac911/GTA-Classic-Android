#include <jni.h>
#include <android/native_window_jni.h>
#include <android/log.h>
#include <aaudio/AAudio.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>
#include "app.h"
#include "platform.h"
#include "vfs.h"
#include "vfs_host.h"
#include "direction.h"

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static ANativeWindow *window;
static atomic_bool paused, stopped;
static uint8_t held[KEY_COUNT], snapshot[KEY_COUNT];
static uint16_t pending[64], presses[64];
static int npending, npresses;
static char save_dir[1024];
static double hz = APP_FRAME_HZ;
static AAudioStream *audio;
static char last_log[256];
static bool modern_controls,smooth_fps;
static int vehicle_mode; /* 0 classic, 1 manual F/R, 2 automatic */
static int resolution_scale=1;
static int game_width=640;
static atomic_int game_command,command_status,active_section;
static int pending_cheat;
static bool replaying;
typedef struct { uint8_t keys[KEY_COUNT/8];int16_t heading,vehicle;uint8_t reverse,cheat; } QuickTick;
typedef struct { uint32_t magic,section,count,config;uint64_t initial_hash,final_hash; } QuickHeader;
enum { QUICK_MAGIC=0x37515447, QUICK_MAX=400000 };
static QuickTick *history;static size_t history_count,history_cap;
static unsigned history_serial;static uint64_t history_initial;static bool history_full,history_prewarm;
static int tick_heading=-1;
static QuickTick playback_tick;
static QuickTick *recording_tick;
static char log_path[1200];
static void log_line(const char *msg){if(!log_path[0])return;FILE *f=fopen(log_path,"a");if(f){fprintf(f,"%s\n",msg);fclose(f);}}
static int buffer_w,buffer_h;
static atomic_uint_fast64_t presented_frames;
static atomic_uint_fast32_t presented_size;
static atomic_int joystick_heading=-1;
/* Zero means no modern car; other values encode (car id + 1) and reverse bit. */
static atomic_int drive_state;
static int sync_drive(int car){int base=car<0?0:(car+1)*2;int old=atomic_load(&drive_state);while((old&~1)!=base){if(atomic_compare_exchange_weak(&drive_state,&old,base))return base;}return old;}
int android_vehicle_reverse(int car_id,int body_heading,int target){if(replaying)return playback_tick.reverse;int state=sync_drive(car_id);int r=state&1;if(vehicle_mode==2){r=android_auto_reverse(body_heading,target,r);atomic_store(&drive_state,(state&~1)|r);}if(recording_tick)recording_tick->reverse=r;return r;}

void plat_log(const char *msg) { __android_log_print(ANDROID_LOG_INFO,"OpenGTA", "%s",msg);log_line(msg);snprintf(last_log,sizeof last_log,"%s",msg); }
uint32_t plat_pad(int player) { return 0; }
bool plat_keys(uint8_t keys[KEY_COUNT]) { memcpy(keys,snapshot,KEY_COUNT); return true; }
int plat_key_presses(uint16_t *codes,int cap) { int n=npresses<cap?npresses:cap; memcpy(codes,presses,n*sizeof *codes); return n; }
bool plat_param(const char *name,char *dst,size_t cap) { if(!strcmp(name,"hires")){snprintf(dst,cap,"%d",resolution_scale);return true;}if(!strcmp(name,"smooth")){snprintf(dst,cap,"%d",smooth_fps?1:0);return true;}if(!strcmp(name,"game_width")){snprintf(dst,cap,"%d",game_width);return true;}return false; }
static int movement_heading(void){return tick_heading;}
static void sample_heading(void){int j=atomic_load_explicit(&joystick_heading,memory_order_relaxed);tick_heading=j>=0?j:android_direction_heading((int)snapshot[0x14d]-(int)snapshot[0x14b],(int)snapshot[0x150]-(int)snapshot[0x148]);}
int android_modern_heading(void) { return replaying?playback_tick.heading:(modern_controls?movement_heading():-2); }
int android_vehicle_heading(void) { return replaying?playback_tick.vehicle:(vehicle_mode?movement_heading():-2); }
void plat_set_frame_rate(double rate) { hz=rate; }
void plat_present(const uint32_t *rgba,int w,int h) {
    if(replaying)return;
    pthread_mutex_lock(&lock);
    if(window) {
        if(buffer_w!=w||buffer_h!=h){if(ANativeWindow_setBuffersGeometry(window,w,h,WINDOW_FORMAT_RGBA_8888)==0){buffer_w=w;buffer_h=h;}}
        ANativeWindow_Buffer b;
        if(ANativeWindow_lock(window,&b,NULL)==0) {
            bool valid=b.width==w && b.height==h;
            if(!valid)buffer_w=buffer_h=0; /* the view may have resized between menu and gameplay */
            if(valid) for(int y=0;y<h;y++) memcpy((uint32_t*)b.bits+y*b.stride,rgba+y*w,w*4);
            if(ANativeWindow_unlockAndPost(window)==0 && valid){
                atomic_store_explicit(&presented_size,((uint32_t)w<<16)|(uint32_t)h,memory_order_relaxed);
                atomic_fetch_add_explicit(&presented_frames,1,memory_order_relaxed);
            }
        }
    }
    pthread_mutex_unlock(&lock);
}
static bool safe_name(const char *name) { return *name && !strchr(name,'/') && !strchr(name,'\\') && strcmp(name,".") && strcmp(name,".."); }
uint8_t *plat_load_user_file(const char *name,size_t *size) {
    if(!safe_name(name))return NULL; char path[1200]; snprintf(path,sizeof path,"%s/%s",save_dir,name);
    FILE *f=fopen(path,"rb"); if(!f)return NULL;
    if(fseek(f,0,SEEK_END)!=0){fclose(f);return NULL;} long n=ftell(f); rewind(f);
    if(n<0 || n>64*1024*1024){fclose(f);return NULL;} uint8_t *p=malloc(n?n:1);
    if(!p || fread(p,1,n,f)!=(size_t)n){free(p);fclose(f);return NULL;} fclose(f); *size=n; return p;
}
bool plat_save_user_file(const char *name,const void *data,size_t size) {
    if(!safe_name(name))return false; char path[1200],tmp[1220]; snprintf(path,sizeof path,"%s/%s",save_dir,name); snprintf(tmp,sizeof tmp,"%s.tmp",path);
    FILE *f=fopen(tmp,"wb"); if(!f)return false; bool ok=fwrite(data,1,size,f)==size; if(fclose(f)!=0)ok=false;
    if(ok)ok=rename(tmp,path)==0; if(!ok)unlink(tmp); return ok;
}
static uint32_t quick_config(void){return (uint32_t)game_width|(modern_controls?1u<<16:0)|(vehicle_mode?1u<<17:0)|(vehicle_mode==2?1u<<19:0);}
static void track_mission(bool prewarm){int section=app_mission_section();unsigned serial=app_mission_serial();atomic_store(&active_section,section);if(section&&serial!=history_serial){history_serial=serial;history_count=0;history_full=false;history_initial=app_checkpoint_hash();history_prewarm=prewarm;}}
static void record_tick(int cheat){recording_tick=NULL;if(!app_mission_section()||history_full)return;if(history_count>=QUICK_MAX){history_full=true;return;}if(history_count==history_cap){size_t n=history_cap?history_cap*2:4096;if(n>QUICK_MAX)n=QUICK_MAX;QuickTick *p=realloc(history,n*sizeof *p);if(!p){history_full=true;return;}history=p;history_cap=n;}QuickTick *t=&history[history_count++];memset(t,0,sizeof *t);for(int k=0;k<KEY_COUNT;k++)if(snapshot[k])t->keys[k>>3]|=1u<<(k&7);t->heading=android_modern_heading();t->vehicle=android_vehicle_heading();t->reverse=atomic_load(&drive_state)&1;t->cheat=cheat;recording_tick=t;}
static int quick_save(void){int section=app_mission_section();if(!section||history_full||!history_count)return 3;size_t bytes=sizeof(QuickHeader)+history_count*sizeof(QuickTick);uint8_t *b=malloc(bytes);if(!b)return 3;QuickHeader h={QUICK_MAGIC,(uint32_t)section,(uint32_t)history_count,quick_config()|(history_prewarm?1u<<18:0),history_initial,app_checkpoint_hash()};memcpy(b,&h,sizeof h);memcpy(b+sizeof h,history,history_count*sizeof(QuickTick));bool ok=plat_save_user_file("QUICK07.DAT",b,bytes);free(b);return ok?1:3;}
static int quick_load(void){size_t bytes=0;uint8_t *b=plat_load_user_file("QUICK07.DAT",&bytes);if(!b||bytes<sizeof(QuickHeader)){free(b);return 3;}QuickHeader h;memcpy(&h,b,sizeof h);if(h.magic!=QUICK_MAGIC||h.section!=(uint32_t)app_mission_section()||(h.config&~(1u<<18))!=quick_config()||h.initial_hash!=history_initial||!h.count||h.count>QUICK_MAX||bytes!=sizeof h+(size_t)h.count*sizeof(QuickTick)){free(b);return 3;}QuickTick *ticks=(QuickTick*)(b+sizeof h);for(unsigned i=0;i<h.count;i++)if(ticks[i].heading<-2||ticks[i].heading>1023||ticks[i].vehicle<-2||ticks[i].vehicle>1023||ticks[i].reverse>1||ticks[i].cheat>5){free(b);return 3;}
    replaying=true;bool ok=app_restart_mission();float a[630];if(ok&&(h.config&(1u<<18)))app_audio(a,315);for(unsigned i=0;ok&&i<h.count&&!stopped;i++){playback_tick=ticks[i];for(int k=0;k<KEY_COUNT;k++)snapshot[k]=(playback_tick.keys[k>>3]>>(k&7))&1;npresses=0;if(playback_tick.cheat)app_cheat(playback_tick.cheat);ok=app_frame()&&app_mission_section()==(int)h.section;app_audio(a,315);}replaying=false;ok=ok&&!stopped&&app_checkpoint_hash()==h.final_hash;
    if(ok){QuickTick *p=realloc(history,(size_t)h.count*sizeof *p);if(p){history=p;history_cap=history_count=h.count;memcpy(history,ticks,history_count*sizeof *p);history_serial=app_mission_serial();history_full=false;history_initial=h.initial_hash;history_prewarm=(h.config&(1u<<18))!=0;}else history_full=true;int car=app_vehicle_id();atomic_store(&drive_state,car<0?0:(car+1)*2+(ticks[h.count-1].reverse?1:0));}else{history_full=true;history_serial=app_mission_serial();plat_log("Quick load state verification failed");}free(b);memset(snapshot,0,sizeof snapshot);if(app_smooth_active())app_smooth_present(1);return ok?2:4;}
static void audio_open(void) {
    AAudioStreamBuilder *b=NULL; if(AAudio_createStreamBuilder(&b)!=AAUDIO_OK)return;
    AAudioStreamBuilder_setDirection(b,AAUDIO_DIRECTION_OUTPUT); AAudioStreamBuilder_setFormat(b,AAUDIO_FORMAT_PCM_FLOAT);
    AAudioStreamBuilder_setChannelCount(b,2); AAudioStreamBuilder_setSampleRate(b,APP_AUDIO_RATE);
    if(AAudioStreamBuilder_openStream(b,&audio)==AAUDIO_OK) AAudioStream_requestStart(audio); else audio=NULL;
    AAudioStreamBuilder_delete(b);
}
static double now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC,&t); return t.tv_sec+t.tv_nsec/1e9; }
static void delay(double sec) { if(sec<=0)return; struct timespec t={(time_t)sec,(long)((sec-(time_t)sec)*1e9)}; nanosleep(&t,NULL); }
JNIEXPORT void JNICALL Java_com_androgaming_gta1_MainActivity_surface(JNIEnv *e,jclass c,jobject s) {
    pthread_mutex_lock(&lock); if(window)ANativeWindow_release(window); window=s?ANativeWindow_fromSurface(e,s):NULL; buffer_w=buffer_h=0; pthread_mutex_unlock(&lock);
}
JNIEXPORT void JNICALL Java_com_androgaming_gta1_MainActivity_key(JNIEnv *e,jclass c,jint code,jboolean down) {
    if(code<0 || code>=KEY_COUNT)return; pthread_mutex_lock(&lock);
    if(down && !held[code] && npending<64)pending[npending++]=code; held[code]=down; pthread_mutex_unlock(&lock);
}
JNIEXPORT void JNICALL Java_com_androgaming_gta1_MainActivity_pauseNative(JNIEnv *e,jclass c,jboolean p) {
    paused=p; if(p){pthread_mutex_lock(&lock);memset(held,0,sizeof held);npending=0;pthread_mutex_unlock(&lock);}
}
JNIEXPORT void JNICALL Java_com_androgaming_gta1_MainActivity_stopNative(JNIEnv *e,jclass c) { stopped=true; }
JNIEXPORT void JNICALL Java_com_androgaming_gta1_MainActivity_joystickHeading(JNIEnv *e,jclass c,jint h){atomic_store_explicit(&joystick_heading,h>=0&&h<1024?h:-1,memory_order_relaxed);}
JNIEXPORT jint JNICALL Java_com_androgaming_gta1_MainActivity_vehicleMode(JNIEnv *e,jclass c){int s=atomic_load(&drive_state);return s?1+(s&1):0;}
JNIEXPORT void JNICALL Java_com_androgaming_gta1_MainActivity_toggleDrive(JNIEnv *e,jclass c){int s=atomic_load(&drive_state),base=s&~1;while(s&&(s&~1)==base&&!atomic_compare_exchange_weak(&drive_state,&s,s^1)){} }
JNIEXPORT jlong JNICALL Java_com_androgaming_gta1_MainActivity_presentedFrames(JNIEnv *e,jclass c) { return (jlong)atomic_load_explicit(&presented_frames,memory_order_relaxed); }
JNIEXPORT jint JNICALL Java_com_androgaming_gta1_MainActivity_presentedSize(JNIEnv *e,jclass c) { return (jint)atomic_load_explicit(&presented_size,memory_order_relaxed); }
JNIEXPORT jint JNICALL Java_com_androgaming_gta1_MainActivity_missionActive(JNIEnv *e,jclass c){return atomic_load(&active_section);}
JNIEXPORT void JNICALL Java_com_androgaming_gta1_MainActivity_gameCommand(JNIEnv *e,jclass c,jint cmd){if(cmd==1||cmd==2||(cmd>=11&&cmd<=15)){int old=0;if(atomic_compare_exchange_strong(&game_command,&old,cmd))atomic_store(&command_status,5);}}
JNIEXPORT jint JNICALL Java_com_androgaming_gta1_MainActivity_commandStatus(JNIEnv *e,jclass c){int s=atomic_load(&command_status);if(s!=5)atomic_store(&command_status,0);return s;}
JNIEXPORT jstring JNICALL Java_com_androgaming_gta1_MainActivity_runGame(JNIEnv *e,jclass c,jstring data,jstring saves,jboolean modern,jint scale,jint vehicle,jboolean smooth,jint width) {
    stopped=false;
    atomic_store(&active_section,0);atomic_store(&game_command,0);atomic_store(&command_status,0);history_count=0;history_serial=0;history_full=false;pending_cheat=0;replaying=false;
    atomic_store(&drive_state,0);
    atomic_store_explicit(&joystick_heading,-1,memory_order_relaxed);
    atomic_store_explicit(&presented_size,0,memory_order_relaxed);
    modern_controls=modern;vehicle_mode=vehicle>=0&&vehicle<=2?vehicle:2;smooth_fps=smooth;resolution_scale=scale>=1&&scale<=3?scale:1;
    game_width=width>=640&&width<=1280?(width&~1):640;
    const char *d=(*e)->GetStringUTFChars(e,data,NULL),*s=(*e)->GetStringUTFChars(e,saves,NULL);
    snprintf(save_dir,sizeof save_dir,"%s",s); (*e)->ReleaseStringUTFChars(e,saves,s);
    snprintf(log_path,sizeof log_path,"%s/../diagnostics/native.log",save_dir);FILE *lf=fopen(log_path,"w");if(lf){fprintf(lf,"GTA Android 0.7.1: native session start, width=%d, scale=%d, smooth=%d\n",game_width,resolution_scale,smooth_fps);fclose(lf);}
    bool mounted=vfs_mount_path(d); (*e)->ReleaseStringUTFChars(e,data,d);
    if(!mounted)return (*e)->NewStringUTF(e,"Cannot mount game data.");
    if(!app_init()){vfs_unmount();return (*e)->NewStringUTF(e,last_log);}
    track_mission(false);
    audio_open(); double next=now(),display=next,last_logic=next,fraction=0; unsigned serial=0;float samples[4096]; bool active=true;
    while(!stopped) {
        int cmd=atomic_exchange(&game_command,0);if(cmd==1||cmd==2){int result=cmd==1?quick_save():quick_load();atomic_store(&command_status,result);next=display=last_logic=now();}else if(cmd>=11&&cmd<=15){pending_cheat=cmd-10;atomic_store(&command_status,0);}
        pthread_mutex_lock(&lock); bool ready=window!=NULL;pthread_mutex_unlock(&lock);
        if(paused || !ready){if(active&&audio)AAudioStream_requestPause(audio);active=false;delay(.03);next=display=last_logic=now();continue;}
        if(!active&&audio)AAudioStream_requestStart(audio);active=true;
        double t=now();
        if(t>=next){
            pthread_mutex_lock(&lock);memcpy(snapshot,held,sizeof held);npresses=npending;memcpy(presses,pending,npending*sizeof *presses);npending=0;pthread_mutex_unlock(&lock);
            sample_heading();
            double tick_rate=hz,tick_time=next;
            int cheat=pending_cheat;pending_cheat=0;record_tick(cheat);if(cheat)app_cheat(cheat);
            bool running=app_frame();recording_tick=NULL;if(!running)break;
            track_mission(true);
            sync_drive(vehicle_mode?app_vehicle_id():-1);
            fraction+=APP_AUDIO_RATE/hz;unsigned n=(unsigned)fraction;fraction-=n;if(n>2048)n=2048;
            app_audio(samples,n);if(audio)AAudioStream_write(audio,samples,n,0);
            next+=1/tick_rate;
            if(app_smooth_active()){unsigned s=app_smooth_serial();if(s!=serial){serial=s;last_logic=tick_time;}}
        }
        t=now();if(app_smooth_active()&&t>=display&&t<next+1.0/hz){
            /* Interpolate between completed logic states, one original tick behind.
               The 60 Hz display clock never advances gameplay or audio. */
            app_smooth_present((t-last_logic)*(70.0/3.0));
            display+=1.0/60.0;if(display<now()-1.0/60.0)display=now();
        }else if(!app_smooth_active()){serial=0;display=t;}
        /* If rendering falls behind, catch up the original logic first. A long
           stall is treated like a pause, not an unlimited burst of simulation. */
        t=now();if(next<t-(app_smooth_active()?.5:.15))next=t;double wake=app_smooth_active()&&display<next?display:next;delay(wake-t);
    }
    sync_drive(-1);atomic_store(&active_section,0);if(audio){AAudioStream_requestStop(audio);AAudioStream_close(audio);audio=NULL;} app_exit();vfs_unmount();free(history);history=NULL;history_count=history_cap=0;log_line("Native session ended normally"); return NULL;
}
