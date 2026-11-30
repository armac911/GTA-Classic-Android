#pragma once
/* Screen coordinates: +x right, +y down. GTA has 1024 heading units per turn. */
static inline int android_direction_heading(int x, int y) {
    if (!x && !y) return -1;
    if (y < 0) return x < 0 ? 640 : x > 0 ? 384 : 512;
    if (y > 0) return x < 0 ? 896 : x > 0 ? 128 : 0;
    return x < 0 ? 768 : 256;
}
/* -2 = classic controls, -1 = modern but no direction, otherwise world heading. */
int android_modern_heading(void);
int android_vehicle_heading(void);
int android_vehicle_reverse(int car_id,int body_heading,int target);
/* Hysteresis around sideways input avoids repeatedly switching gears. */
static inline int android_auto_reverse(int body,int target,int previous){
    if(target<0)return previous;
    int d=((target-body+512)&1023)-512;
    if(d<0)d=-d;
    return previous?d>228:d>=284;
}
/* Forward is the heading convention shared by the player and car physics. */
static inline int android_vehicle_steer(int heading,int target){int d=((target-heading+512)&1023)-512;return d>20?-7:d<-20?7:0;}
/* In reverse the rear points toward the requested travel direction, and steering
   is inverted because the car's longitudinal velocity is negative. */
static inline int android_vehicle_direction_steer(int heading,int target,int reverse){return reverse?-android_vehicle_steer(heading,(target+512)&1023):android_vehicle_steer(heading,target);}
