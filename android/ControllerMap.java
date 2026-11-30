package com.androgaming.gta1;

import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.InputDevice;

final class ControllerMap {
    static final int REVERSE=0x200;
    static final String[] LABELS={"Up / accelerate","Down / brake","Left / steer","Right / steer","Enter / exit / confirm","Fire","Jump / handbrake","Horn","Next weapon","Previous weapon","Back / pause","Forward / reverse (modern driving)"};
    static final int[] SCANS={0x148,0x150,0x14b,0x14d,0x1c,0x1d,0x39,0x0f,0x2d,0x2c,1,REVERSE};
    static final int[] DEFAULTS={KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_BUTTON_A,KeyEvent.KEYCODE_BUTTON_Y,KeyEvent.KEYCODE_BUTTON_B,KeyEvent.KEYCODE_BUTTON_L1,KeyEvent.KEYCODE_BUTTON_X,KeyEvent.KEYCODE_BUTTON_R1,KeyEvent.KEYCODE_BUTTON_START,KeyEvent.KEYCODE_BUTTON_THUMBR};
    static int[] load(SharedPreferences p){int[] a=DEFAULTS.clone();for(int i=0;i<a.length;i++)a[i]=p.getInt("button_"+i,a[i]);if(!p.contains("button_11")){for(int k:new int[]{KeyEvent.KEYCODE_BUTTON_THUMBR,KeyEvent.KEYCODE_BUTTON_SELECT,KeyEvent.KEYCODE_BUTTON_THUMBL,KeyEvent.KEYCODE_BUTTON_L2,KeyEvent.KEYCODE_BUTTON_R2}){boolean used=false;for(int i=0;i<11;i++)if(a[i]==k)used=true;if(!used){a[11]=k;break;}}}return a;}
    static void save(SharedPreferences p,int[] a){SharedPreferences.Editor e=p.edit();for(int i=0;i<a.length;i++)e.putInt("button_"+i,a[i]);e.apply();}
    static int scan(int[] map,int code){for(int i=0;i<map.length;i++)if(map[i]==code)return SCANS[i];return 0;}
    static void assign(int[] map,int action,int key){int old=map[action];for(int i=0;i<map.length;i++)if(i!=action&&map[i]==key)map[i]=old;map[action]=key;}
    static boolean isController(int source,int code){return (source&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||(source&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK||(source&InputDevice.SOURCE_DPAD)==InputDevice.SOURCE_DPAD||KeyEvent.isGamepadButton(code);}
    static String name(int code){return KeyEvent.keyCodeToString(code).replace("KEYCODE_BUTTON_","").replace("KEYCODE_DPAD_","D-pad ").replace("KEYCODE_","");}
}
