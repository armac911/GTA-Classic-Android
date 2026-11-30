package com.androgaming.gta1;

import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.HashMap;
import java.util.Locale;

public class MainActivity extends Activity implements SurfaceHolder.Callback {
    static { System.loadLibrary("opengta"); }
    private static native void surface(Surface s);
    private static native void key(int code, boolean down);
    private static native void pauseNative(boolean p);
    private static native void stopNative();
    private static native String runGame(String data, String saves,boolean modern,int resolution,int vehicle,boolean smooth,int width);
    private static native void joystickHeading(int heading);
    private static native int vehicleMode();
    private static native void toggleDrive();
    private static native long presentedFrames();
    private static native int presentedSize();
    private static native int missionActive();
    private static native void gameCommand(int command);
    private static native int commandStatus();
    private File data, saves;
    private Thread game;
    private boolean destroyed,modern,showFps,smooth,joystick,gearRight;
    private int vehicleControl;
    private int aspectMode,gameWidth=640,frameWidth=640,frameHeight=480;
    private FrameLayout gameRoot;
    private SurfaceView gameView;
    private TouchLayout touchLayout;
    private TextView settingsIcon;
    private boolean autoHide,haptics,settingsOpen,cheatsEnabled,quickBusy;
    private TextView fpsOverlay;
    private TextView gearToggle;
    private int lastGear=-1;
    private final Runnable gearUpdate=new Runnable(){public void run(){if(destroyed)return;refreshGear();refreshAspect();int status=commandStatus();if(status>0&&status!=5){quickBusy=false;Toast.makeText(MainActivity.this,status==1?"Quick save complete":status==2?"Quick load verified":status==4?"Quick load could not verify the replay; restart the mission":"Quick save/load unavailable for this mission or settings",Toast.LENGTH_LONG).show();}fpsHandler.postDelayed(this,80);}};
    private final Handler fpsHandler=new Handler(Looper.getMainLooper());
    private long lastFrames,lastSample;
    private final Runnable fpsUpdate=new Runnable(){public void run(){if(fpsOverlay==null||destroyed)return;long now=SystemClock.elapsedRealtimeNanos(),frames=presentedFrames();int size=presentedSize();double seconds=(now-lastSample)/1e9;long count=frames-lastFrames;if(size!=0&&seconds>0&&count>=0){fpsOverlay.setText(String.format(Locale.US,"FPS: %.1f  |  %d × %d",count/seconds,size>>>16,size&0xffff));}else fpsOverlay.setText("FPS: —");lastSample=now;lastFrames=frames;fpsHandler.postDelayed(this,1000);}};
    private int resolution;
    private int[] mapping;
    private final HashMap<Integer,Integer> sources=new HashMap<>();
    private final int[] keyCounts=new int[513];
    private static final int UP=0x148, DOWN=0x150, LEFT=0x14b, RIGHT=0x14d;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(android.os.Build.VERSION.SDK_INT>=28){WindowManager.LayoutParams a=getWindow().getAttributes();a.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;getWindow().setAttributes(a);}
        immersive();
        data=new File(getFilesDir(),"game"); saves=new File(getFilesDir(),"saves"); saves.mkdirs();
        modern=getIntent().getBooleanExtra("modern",true);resolution=getIntent().getIntExtra("resolution",1);showFps=getIntent().getBooleanExtra("show_fps",true);vehicleControl=getIntent().getIntExtra("vehicle_mode",2);smooth=getIntent().getBooleanExtra("smooth",false);joystick=getIntent().getBooleanExtra("joystick",false);mapping=getIntent().getIntArrayExtra("mapping");if(mapping==null||mapping.length!=ControllerMap.DEFAULTS.length)mapping=ControllerMap.DEFAULTS.clone();
        gearRight=getIntent().getBooleanExtra("gear_right",true);aspectMode=getIntent().getIntExtra("aspect",0);
        autoHide=getIntent().getBooleanExtra("auto_hide",true);haptics=getIntent().getBooleanExtra("haptics",true);cheatsEnabled=false;PortFiles.installCrashHandler(this);new File(getFilesDir(),"diagnostics").mkdirs();
        if(aspectMode==1)gameWidth=854;else if(aspectMode==2){android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(dm);int w=Math.max(dm.widthPixels,dm.heightPixels),h=Math.min(dm.widthPixels,dm.heightPixels);if(h>0)gameWidth=Math.max(640,Math.min(1280,2*(int)Math.round(240.0*w/h)));}
        if(ready()) launch(); else finish();
    }
    private boolean ready(){return new File(data,"data1.cab").isFile() && new File(data,"data2.cab").isFile();}
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private void launch(){
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);gameRoot=root;
        SurfaceView view=new SurfaceView(this);gameView=view;view.getHolder().addCallback(this);root.addView(view,new FrameLayout.LayoutParams(1,1,Gravity.CENTER));
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{layoutSurface();if(touchLayout!=null)touchLayout.apply();});
        root.setMotionEventSplittingEnabled(true);
        // Single sliding D-pad supports diagonals with one finger, not two separate taps.
        View left=joystick?new VirtualJoystick():new DirectionPad();
        touchLayout=new TouchLayout(this,root);touchLayout.add("Movement",left,162,150,6,8,false);
        if(vehicleControl==1){gearToggle=new TextView(this);gearToggle.setGravity(Gravity.CENTER);gearToggle.setTypeface(Typeface.DEFAULT,Typeface.BOLD);gearToggle.setTextSize(14);gearToggle.setVisibility(View.GONE);gearToggle.setOnClickListener(v->{pulse();toggleDrive();refreshGear();});touchLayout.add("F/R",gearToggle,118,40,gearRight?19:28,164,gearRight);}
        touchLayout.add("CAR / OK",button("CAR / OK",0x1c),68,46,80,110,true);touchLayout.add("FIRE",button("FIRE",0x1d),68,46,8,110,true);touchLayout.add("JUMP",button("JUMP",0x39),68,46,80,60,true);touchLayout.add("HORN",button("HORN",0x0f),68,46,8,60,true);touchLayout.add("WEAPON",button("WEAPON",0x2d),68,46,80,10,true);touchLayout.add("BACK",button("BACK",0x01),68,46,8,10,true);
        // Keep touch controls clear of notches/camera cutouts while the world fills the display.
        root.setOnApplyWindowInsetsListener((v,insets)->{int safeL=0,safeR=0,safeB=0;if(android.os.Build.VERSION.SDK_INT>=28){DisplayCutout cut=insets.getDisplayCutout();if(cut!=null){safeL=cut.getSafeInsetLeft();safeR=cut.getSafeInsetRight();safeB=cut.getSafeInsetBottom();}}touchLayout.insets(safeL,safeR,safeB);return insets;});
        if(showFps){fpsOverlay=new TextView(this);fpsOverlay.setText("FPS: —");fpsOverlay.setTextColor(Color.WHITE);fpsOverlay.setTextSize(13);fpsOverlay.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);fpsOverlay.setPadding(dp(7),dp(4),dp(7),dp(4));fpsOverlay.setBackgroundColor(0xc0000000);FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);fp.topMargin=dp(8);fp.leftMargin=dp(38);root.addView(fpsOverlay,fp);}
        settingsIcon=new TextView(this);settingsIcon.setText("⚙");settingsIcon.setTextColor(Color.WHITE);settingsIcon.setTextSize(26);settingsIcon.setGravity(Gravity.CENTER);settingsIcon.setContentDescription("In-game settings");android.graphics.drawable.GradientDrawable gd=new android.graphics.drawable.GradientDrawable();gd.setColor(0x99505a66);gd.setCornerRadius(dp(23));gd.setStroke(dp(1),0x90ffffff);settingsIcon.setBackground(gd);FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.CENTER_HORIZONTAL);sp.topMargin=dp(6);root.addView(settingsIcon,sp);settingsIcon.setOnClickListener(v->settingsMenu());
        setContentView(root);root.requestApplyInsets();root.setFocusableInTouchMode(true);root.requestFocus();
    }
    private void refreshAspect(){int size=presentedSize();int w=size>>>16,h=size&0xffff;if(w>0&&h>0&&(w!=frameWidth||h!=frameHeight)){frameWidth=w;frameHeight=h;layoutSurface();}}
    private void layoutSurface(){if(gameRoot==null||gameView==null)return;int w=gameRoot.getWidth(),h=gameRoot.getHeight();if(w<=0||h<=0)return;int sw=Math.min(w,(int)Math.round((double)h*frameWidth/frameHeight)),sh=Math.min(h,(int)Math.round((double)sw*frameHeight/frameWidth));FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)gameView.getLayoutParams();if(p.width!=sw||p.height!=sh){p.width=sw;p.height=sh;gameView.setLayoutParams(p);}}
    private void settingsMenu(){if(settingsOpen||touchLayout.editing()||quickBusy)return;pulse();settingsOpen=true;submenuOpen=false;clearSources();joystickHeading(-1);pauseNative(true);String[] items={"Resume game","Customize touch controls","Quick save (experimental)","Quick load (experimental)","Cheats", "Return to launcher"};android.app.AlertDialog d=new android.app.AlertDialog.Builder(this).setTitle("GTA • In-game settings").setItems(items,(dlg,n)->{if(n==1){touchLayout.setHidden(false);settingsIcon.setVisibility(View.GONE);touchLayout.edit(()->{settingsIcon.setVisibility(View.VISIBLE);settingsOpen=false;lastGear=-1;refreshGear();pauseNative(false);});lastGear=-1;refreshGear();}else if(n==2||n==3){if(missionActive()==0){Toast.makeText(this,"Start a mission first",Toast.LENGTH_SHORT).show();return;}if(n==3){submenuOpen=true;new android.app.AlertDialog.Builder(this).setTitle("Quick load?").setMessage("Reconstructs the recorded mission from its start. Current mission progress will be replaced, even if verification fails. Use the same mission and settings; longer sessions can take time.").setNegativeButton("Cancel",(a,b)->resumeAfterMenu()).setPositiveButton("Load",(a,b)->requestQuick(2)).setOnCancelListener(a->resumeAfterMenu()).show();}else requestQuick(1);}else if(n==4){cheatMenu();}else if(n==5){settingsOpen=false;stopNative();}}).create();d.setOnDismissListener(x->{if(!touchLayout.editing()&&!quickBusy&&settingsOpen){/* Submenus maintain their own pause. */if(!submenuOpen)resumeAfterMenu();}});d.show();}
    private boolean submenuOpen;
    private void resumeAfterMenu(){submenuOpen=false;settingsOpen=false;pauseNative(false);}
    private void requestQuick(int type){quickBusy=true;settingsOpen=false;submenuOpen=false;gameCommand(type);Toast.makeText(this,type==1?"Saving checkpoint…":"Replaying checkpoint…",Toast.LENGTH_LONG).show();pauseNative(false);}
    private void cheatMenu(){submenuOpen=true;if(missionActive()==0){Toast.makeText(this,"Start a mission first",Toast.LENGTH_SHORT).show();resumeAfterMenu();return;}if(!cheatsEnabled){new android.app.AlertDialog.Builder(this).setTitle("Enable cheats?").setMessage("Cheats are off by default. They may affect your score and mission progress.").setNegativeButton("Cancel",(d,w)->resumeAfterMenu()).setPositiveButton("Enable",(d,w)->{cheatsEnabled=true;cheatChoices();}).setOnCancelListener(d->resumeAfterMenu()).show();}else cheatChoices();}
    private void cheatChoices(){String[] items={"All weapons and armour","Extra life","10× score multiplier","Clear wanted level","Infinite lives","Disable cheats"};new android.app.AlertDialog.Builder(this).setTitle("Cheats").setItems(items,(d,n)->{if(n==5)cheatsEnabled=false;else gameCommand(11+n);resumeAfterMenu();}).setNegativeButton("Cancel",(d,w)->resumeAfterMenu()).setOnCancelListener(d->resumeAfterMenu()).show();}
    private void controllerUsed(){if(autoHide&&touchLayout!=null&&!touchLayout.hidden()&&!touchLayout.editing()){touchLayout.setHidden(true);refreshGear();}}
    @Override public boolean dispatchTouchEvent(MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&touchLayout!=null&&touchLayout.hidden()&&!touchLayout.editing()){touchLayout.setHidden(false);lastGear=-1;refreshGear();}return super.dispatchTouchEvent(e);}
    private void sendKey(int code,boolean down){if(code==ControllerMap.REVERSE){if(down&&vehicleControl==1){toggleDrive();refreshGear();}}else key(code,down);}
    private void pulse(){if(haptics&&gameRoot!=null)gameRoot.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);}
    private void source(int id,int code,boolean down){if(quickBusy&&down)return;Integer old=sources.get(id);if(old!=null&&(!down||old!=code)){sources.remove(id);if(--keyCounts[old]==0)sendKey(old,false);}if(down&&code>0&&code<keyCounts.length&&!sources.containsKey(id)){sources.put(id,code);if(keyCounts[code]++==0){sendKey(code,true);if(id>=20000&&id<40000)pulse();}}}
    private void clearSources(){for(int i=0;i<keyCounts.length;i++){if(keyCounts[i]>0)sendKey(i,false);keyCounts[i]=0;}sources.clear();}
    private void refreshGear(){if(gearToggle==null)return;boolean edit=touchLayout!=null&&touchLayout.editing();int mode=vehicleMode();int visible=edit?1:mode;gearToggle.setVisibility(visible==0||(!edit&&touchLayout!=null&&touchLayout.hidden())?View.GONE:View.VISIBLE);if(visible==0||visible==lastGear)return;lastGear=visible;int accent=visible==2?0xffffbc57:0xff75e59a;gearToggle.setText(visible==2?"R  ·  REVERSE":"F  ·  FORWARD");gearToggle.setContentDescription(visible==2?"Reverse selected. Tap for forward":"Forward selected. Tap for reverse");gearToggle.setTextColor(accent);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xe0323841,0xe014171d});bg.setCornerRadius(dp(20));bg.setStroke(dp(2),accent);gearToggle.setBackground(bg);}
    private View button(String label,int code){ActionButton b=new ActionButton(label,code);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(68),dp(46));p.setMargins(dp(2),dp(2),dp(2),dp(2));b.setLayoutParams(p);return b;}
    private final class ActionButton extends View {
        final String label;final int code;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);boolean down;
        ActionButton(String label,int code){super(MainActivity.this);this.label=label;this.code=code;setContentDescription(label);setClickable(true);}
        @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:down=true;source(20000+code,code,true);invalidate();return true;case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:down=false;source(20000+code,code,false);invalidate();return true;default:return true;}}
        private void line(Canvas c,float x,float y,float x2,float y2){c.drawLine(x,y,x2,y2,paint);}
        @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),r=dp(10),m=dp(1);int accent=code==0x1d?0xffff746a:code==0x1c?0xff81e6a0:code==0x39?0xff80cfff:code==0x0f?0xffffcb72:code==0x2d?0xffc4afff:0xffd5dbe4;paint.setStyle(Paint.Style.FILL);paint.setShader(new LinearGradient(0,0,0,h,down?0xe0703d25:0xc23c4653,down?0xe03d2219:0xc0151921,Shader.TileMode.CLAMP));c.drawRoundRect(m,m,w-m,h-m,r,r,paint);paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(down?2:1));paint.setColor(down?accent:0xb0bac1cb);c.drawRoundRect(m,m,w-m,h-m,r,r,paint);c.save();c.translate(w/2f,h*.36f);c.scale(dp(1f),dp(1f));paint.setColor(accent);paint.setStrokeWidth(1.8f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            switch(code){case 0x1c:c.drawRoundRect(-9,-3,9,5,2,2,paint);line(c,-7,-3,-4,-7);line(c,-4,-7,4,-7);line(c,4,-7,7,-3);line(c,-6,5,-6,7);line(c,6,5,6,7);break;case 0x1d:c.drawCircle(0,0,6,paint);line(c,-9,0,-4,0);line(c,4,0,9,0);line(c,0,-9,0,-4);line(c,0,4,0,9);break;case 0x39:line(c,0,7,0,-7);line(c,0,-7,-6,-1);line(c,0,-7,6,-1);line(c,-7,8,7,8);break;case 0x0f:line(c,-8,-3,-3,-3);line(c,-3,-3,3,-7);line(c,3,-7,3,7);line(c,3,7,-3,3);line(c,-3,3,-8,3);line(c,-8,3,-8,-3);c.drawArc(1,-5,11,5,-65,130,false,paint);break;case 0x2d:line(c,-8,-4,7,-4);line(c,7,-4,3,-8);line(c,7,-4,3,0);line(c,8,5,-7,5);line(c,-7,5,-3,1);line(c,-7,5,-3,9);break;default:line(c,-8,0,8,0);line(c,-8,0,-2,-6);line(c,-8,0,-2,6);break;}c.restore();paint.setStyle(Paint.Style.FILL);paint.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));paint.setTextSize(dp(10));paint.setTextAlign(Paint.Align.CENTER);paint.setColor(Color.WHITE);c.drawText(label,w/2f,h*.83f,paint);}
    }
    private final class DirectionPad extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);int x,y;
        DirectionPad(){super(MainActivity.this);setContentDescription("Directional pad");}
        private void update(int dx,int dy){x=dx;y=dy;source(30001,LEFT,x<0);source(30002,RIGHT,x>0);source(30003,UP,y<0);source(30004,DOWN,y>0);invalidate();}
        @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:case MotionEvent.ACTION_MOVE:float dx=e.getX()/getWidth()-.5f,dy=e.getY()/getHeight()-.5f;update(dx>.16f?1:dx<-.16f?-1:0,dy>.16f?1:dy<-.16f?-1:0);return true;case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:update(0,0);return true;default:return true;}}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth()/3f,h=getHeight()/3f;draw(c,w,h,1,0,"▲",y<0);draw(c,w,h,0,1,"◀",x<0);draw(c,w,h,2,1,"▶",x>0);draw(c,w,h,1,2,"▼",y>0);}
        private void draw(Canvas c,float w,float h,int col,int row,String label,boolean active){float l=col*w,t=row*h;paint.setColor(active?0xb0996600:0x80505050);c.drawRoundRect(l+dp(2),t+dp(2),l+w-dp(2),t+h-dp(2),dp(5),dp(5),paint);paint.setColor(Color.WHITE);paint.setTextSize(dp(18));paint.setTextAlign(Paint.Align.CENTER);c.drawText(label,l+w/2,t+h/2-(paint.ascent()+paint.descent())/2,paint);}
    }
    private final class VirtualJoystick extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);float dx,dy;
        VirtualJoystick(){super(MainActivity.this);setContentDescription("Virtual joystick");}
        private float radius(){return Math.min(getWidth(),getHeight())*.39f;}
        private void update(float px,float py){float r=radius();if(r<=0)return;dx=px/r;dy=py/r;float len=(float)Math.hypot(dx,dy);if(len>1){dx/=len;dy/=len;}if(len<.18f){dx=dy=0;joystickHeading(-1);}else joystickHeading(((int)Math.round(Math.atan2(dx,dy)*1024/(2*Math.PI)))&1023);source(30001,LEFT,dx<-.30f);source(30002,RIGHT,dx>.30f);source(30003,UP,dy<-.30f);source(30004,DOWN,dy>.30f);invalidate();}
        @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:case MotionEvent.ACTION_MOVE:update(e.getX()-getWidth()/2f,e.getY()-getHeight()/2f);return true;case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:update(0,0);return true;default:return true;}}
        @Override protected void onDraw(Canvas c){float x=getWidth()/2f,y=getHeight()/2f,r=radius();paint.setColor(0x80505050);c.drawCircle(x,y,r,paint);paint.setColor(0x80ffffff);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));c.drawCircle(x,y,r,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(0xb0dddddd);c.drawCircle(x+dx*r*.68f,y+dy*r*.68f,r*.31f,paint);}
    }
    @Override public void surfaceCreated(SurfaceHolder h){surface(h.getSurface());if(game==null){game=new Thread(null,()->{String error=runGame(data.getAbsolutePath(),saves.getAbsolutePath(),modern,resolution,vehicleControl,smooth,gameWidth);runOnUiThread(()->{if(destroyed)return;if(error!=null){new android.app.AlertDialog.Builder(this).setTitle("Game initialization failed").setMessage(error).setPositiveButton("Close",(d,w)->finish()).show();}else finish();});},"GTA engine",4*1024*1024);game.start();}}
    @Override public void surfaceChanged(SurfaceHolder h,int fmt,int w,int height){}
    @Override public void surfaceDestroyed(SurfaceHolder h){surface(null);}
    @Override protected void onPause(){fpsHandler.removeCallbacks(fpsUpdate);fpsHandler.removeCallbacks(gearUpdate);clearSources();joystickHeading(-1);pauseNative(true);super.onPause();}
    @Override protected void onResume(){super.onResume();pauseNative(settingsOpen||(touchLayout!=null&&touchLayout.editing()));lastGear=-1;refreshGear();refreshAspect();fpsHandler.removeCallbacks(gearUpdate);fpsHandler.postDelayed(gearUpdate,80);if(fpsOverlay!=null){lastFrames=presentedFrames();lastSample=SystemClock.elapsedRealtimeNanos();fpsOverlay.setText("FPS: —");fpsHandler.removeCallbacks(fpsUpdate);fpsHandler.postDelayed(fpsUpdate,1000);}}
    @Override protected void onDestroy(){destroyed=true;fpsHandler.removeCallbacks(fpsUpdate);fpsHandler.removeCallbacks(gearUpdate);stopNative();super.onDestroy();}
    private int scan(int k){switch(k){case KeyEvent.KEYCODE_DPAD_UP:return UP;case KeyEvent.KEYCODE_DPAD_DOWN:return DOWN;case KeyEvent.KEYCODE_DPAD_LEFT:return LEFT;case KeyEvent.KEYCODE_DPAD_RIGHT:return RIGHT;case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_BUTTON_A:return 0x1c;case KeyEvent.KEYCODE_CTRL_LEFT:case KeyEvent.KEYCODE_CTRL_RIGHT:case KeyEvent.KEYCODE_BUTTON_Y:return 0x1d;case KeyEvent.KEYCODE_SPACE:case KeyEvent.KEYCODE_BUTTON_B:return 0x39;case KeyEvent.KEYCODE_BUTTON_X:case KeyEvent.KEYCODE_X:return 0x2d;case KeyEvent.KEYCODE_BUTTON_R1:case KeyEvent.KEYCODE_Z:return 0x2c;case KeyEvent.KEYCODE_BUTTON_L1:case KeyEvent.KEYCODE_TAB:return 0x0f;case KeyEvent.KEYCODE_ESCAPE:case KeyEvent.KEYCODE_BACK:case KeyEvent.KEYCODE_BUTTON_START:return 1;default:return 0;}}
    @Override public boolean dispatchKeyEvent(KeyEvent e){int k=e.getKeyCode();boolean controller=ControllerMap.isController(e.getSource(),k);int code=controller?ControllerMap.scan(mapping,k):scan(k);if(game!=null&&code!=0&&!settingsOpen&&(touchLayout==null||!touchLayout.editing())){if(controller&&e.getAction()==KeyEvent.ACTION_DOWN)controllerUsed();source(1000+k,code,e.getAction()==KeyEvent.ACTION_DOWN);return true;}return super.dispatchKeyEvent(e);}
    private int direction(float value){return value>.45f?1:value<-.45f?-1:0;}
    @Override public boolean onGenericMotionEvent(MotionEvent e){if(game!=null&&!settingsOpen&&(e.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK&&e.getAction()==MotionEvent.ACTION_MOVE){int h=direction(e.getAxisValue(MotionEvent.AXIS_X)),v=direction(e.getAxisValue(MotionEvent.AXIS_Y));int hx=direction(e.getAxisValue(MotionEvent.AXIS_HAT_X)),hy=direction(e.getAxisValue(MotionEvent.AXIS_HAT_Y));boolean l=Math.max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER),e.getAxisValue(MotionEvent.AXIS_BRAKE))>.5f,r=Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER),e.getAxisValue(MotionEvent.AXIS_GAS))>.5f;if(h!=0||v!=0||hx!=0||hy!=0||l||r)controllerUsed();source(40001,LEFT,h<0);source(40002,RIGHT,h>0);source(40003,UP,v<0);source(40004,DOWN,v>0);axisButton(40005,KeyEvent.KEYCODE_DPAD_LEFT,hx<0);axisButton(40006,KeyEvent.KEYCODE_DPAD_RIGHT,hx>0);axisButton(40007,KeyEvent.KEYCODE_DPAD_UP,hy<0);axisButton(40008,KeyEvent.KEYCODE_DPAD_DOWN,hy>0);axisButton(40009,KeyEvent.KEYCODE_BUTTON_L2,l);axisButton(40010,KeyEvent.KEYCODE_BUTTON_R2,r);return true;}return super.onGenericMotionEvent(e);}
    private void axisButton(int id,int k,boolean down){source(id,ControllerMap.scan(mapping,k),down);}
}
