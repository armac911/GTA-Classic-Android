#include "direction.h"
#include <assert.h>
#include <stdio.h>
int main(void){
    for(int h=0;h<1024;h++){
        int back=(h+512)&1023, side=(h+256)&1023;
        assert(android_auto_reverse(h,back,0)==1);
        assert(android_auto_reverse(h,h,1)==0);
        assert(android_auto_reverse(h,side,0)==0);
        assert(android_auto_reverse(h,side,1)==1);
        assert(android_auto_reverse(h,-1,1)==1);
        assert(android_auto_reverse(h,-1,0)==0);
        assert(android_vehicle_direction_steer(h,back,1)==0);
        assert(android_vehicle_direction_steer(h,h,0)==0);
        assert(android_vehicle_direction_steer(h,(back+64)&1023,1)==7);
        assert(android_vehicle_direction_steer(h,(back-64)&1023,1)==-7);
    }
    puts("Automatic F/R: all 1024 headings, steering and hysteresis passed.");
}
