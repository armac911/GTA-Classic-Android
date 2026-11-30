package com.androgaming.gta1;

import android.app.Activity;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Individual touchscreen control positions are saved in normalized screen coordinates. */
final class TouchLayout {
    private static final class Item {String id;View view;int w,h,x,y;boolean right;float nx=-1,ny=-1,size=1,alpha=1;Item(String id,View v,int w,int h,int x,int y,boolean right){this.id=id;view=v;this.w=w;this.h=h;this.x=x;this.y=y;this.right=right;}}
    private final Activity a;private final FrameLayout root;private final File file;private final ArrayList<Item> items=new ArrayList<>();private final Properties saved=new Properties();
    private int left,right,bottom;private boolean editing,hidden;private LinearLayout panel;private TextView selectedText;private SeekBar size,alpha;private Item selected;private boolean syncing;
    TouchLayout(Activity a,FrameLayout root){this.a=a;this.root=root;file=new File(a.getFilesDir(),"touch-layout.properties");try(InputStream in=new FileInputStream(file)){saved.load(in);}catch(IOException ignored){}}
    private int dp(float n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    private float get(String s,float fallback){try{float v=Float.parseFloat(saved.getProperty(s));return Float.isFinite(v)?v:fallback;}catch(Exception e){return fallback;}}
    void add(String id,View v,int w,int h,int x,int y,boolean rightSide){Item i=new Item(id,v,w,h,x,y,rightSide);i.nx=get(id+".x",-1);i.ny=get(id+".y",-1);i.size=Math.max(.5f,Math.min(1.8f,get(id+".size",1)));i.alpha=Math.max(.15f,Math.min(1,get(id+".alpha",1)));items.add(i);root.addView(v,new FrameLayout.LayoutParams(dp(w),dp(h),Gravity.TOP|Gravity.LEFT));}
    void insets(int l,int r,int b){left=l;right=r;bottom=b;apply();}
    void apply(){if(root.getWidth()==0||root.getHeight()==0)return;for(Item i:items)place(i);}
    private void place(Item i){int rw=root.getWidth(),rh=root.getHeight();if(rw<=0||rh<=0)return;int w=Math.min(rw-left-right,dp(i.w*i.size)),h=Math.min(rh-bottom,dp(i.h*i.size));int x=i.nx<0?(i.right?rw-right-dp(i.x)-w:left+dp(i.x)):(int)(i.nx*rw-w/2f),y=i.ny<0?rh-bottom-dp(i.y)-h:(int)(i.ny*rh-h/2f);x=Math.max(left,Math.min(rw-right-w,x));y=Math.max(0,Math.min(rh-bottom-h,y));FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)i.view.getLayoutParams();if(p.width!=w||p.height!=h||p.leftMargin!=x||p.topMargin!=y){p.width=w;p.height=h;p.gravity=Gravity.TOP|Gravity.LEFT;p.leftMargin=x;p.topMargin=y;p.rightMargin=p.bottomMargin=0;i.view.setLayoutParams(p);}i.view.setAlpha(i.alpha);if(i.view instanceof TextView)((TextView)i.view).setTextSize(Math.max(8,14*i.size));}
    void setHidden(boolean hide){hidden=hide;if(!editing)for(Item i:items)i.view.setVisibility(hide?View.GONE:View.VISIBLE);}
    boolean hidden(){return hidden;}
    boolean editing(){return editing;}
    private void select(Item i){selected=i;selectedText.setText(i.id);syncing=true;size.setProgress(Math.round(i.size*100)-50);alpha.setProgress(Math.round(i.alpha*100)-15);syncing=false;}
    void edit(Runnable done){if(editing)return;editing=true;for(Item i:items){i.view.setVisibility(View.VISIBLE);i.view.setOnTouchListener(new View.OnTouchListener(){float downX,downY,startX,startY;public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:select(i);downX=e.getRawX();downY=e.getRawY();startX=v.getLeft()+v.getWidth()/2f;startY=v.getTop()+v.getHeight()/2f;return true;case MotionEvent.ACTION_MOVE:i.nx=(startX+e.getRawX()-downX)/root.getWidth();i.ny=(startY+e.getRawY()-downY)/root.getHeight();i.nx=Math.max(0,Math.min(1,i.nx));i.ny=Math.max(0,Math.min(1,i.ny));place(i);return true;default:return true;}}});}
        panel=new LinearLayout(a);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(8),dp(4),dp(8),dp(4));panel.setBackgroundColor(0xe01b2029);selectedText=new TextView(a);selectedText.setTextColor(Color.WHITE);selectedText.setGravity(Gravity.CENTER);panel.addView(selectedText);size=new SeekBar(a);size.setMax(130);alpha=new SeekBar(a);alpha.setMax(85);addSlider("Size: 50–180%",size);addSlider("Opacity: 15–100%",alpha);LinearLayout row=new LinearLayout(a);Button reset=new Button(a),finish=new Button(a);reset.setText("Reset layout");finish.setText("Done");row.addView(reset,new LinearLayout.LayoutParams(0,dp(42),1));row.addView(finish,new LinearLayout.LayoutParams(0,dp(42),1));panel.addView(row);FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(290),-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);pp.topMargin=dp(6);root.addView(panel,pp);
        SeekBar.OnSeekBarChangeListener l=new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int p,boolean user){if(syncing||selected==null)return;if(b==size)selected.size=(50+p)/100f;else selected.alpha=(15+p)/100f;place(selected);}};size.setOnSeekBarChangeListener(l);alpha.setOnSeekBarChangeListener(l);reset.setOnClickListener(v->{for(Item i:items){i.nx=i.ny=-1;i.size=i.alpha=1;}apply();select(items.get(0));});finish.setOnClickListener(v->{save();root.removeView(panel);editing=false;for(Item i:items)i.view.setOnTouchListener(null);apply();setHidden(false);done.run();});select(items.get(0));apply();}
    private void addSlider(String name,SeekBar bar){TextView t=new TextView(a);t.setText(name);t.setTextColor(Color.LTGRAY);t.setTextSize(11);panel.addView(t);panel.addView(bar);}
    private void save(){for(Item i:items){saved.setProperty(i.id+".x",Float.toString(i.nx));saved.setProperty(i.id+".y",Float.toString(i.ny));saved.setProperty(i.id+".size",Float.toString(i.size));saved.setProperty(i.id+".alpha",Float.toString(i.alpha));}File tmp=new File(file.getParentFile(),file.getName()+".tmp");try(FileOutputStream out=new FileOutputStream(tmp)){saved.store(out,"GTA Classic touch layout");out.getFD().sync();}catch(IOException e){Toast.makeText(a,"Could not save layout",Toast.LENGTH_SHORT).show();return;}if(!tmp.renameTo(file))Toast.makeText(a,"Could not save layout",Toast.LENGTH_SHORT).show();}
}
