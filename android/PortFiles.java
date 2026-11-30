package com.androgaming.gta1;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;
import java.io.*;
import java.util.*;
import java.util.zip.*;

final class PortFiles {
    private static final String[] SAVES={"PLAYER_A.DAT","QUICK07.DAT"};
    private static final int MAX=32*1024*1024;
    static void installCrashHandler(Context c){File dir=new File(c.getFilesDir(),"diagnostics");dir.mkdirs();Thread.UncaughtExceptionHandler original=Thread.getDefaultUncaughtExceptionHandler();Thread.setDefaultUncaughtExceptionHandler((thread,error)->{try(PrintWriter w=new PrintWriter(new FileWriter(new File(dir,"java-crash.log"),false))){w.println("GTA Android 0.7 Java crash "+new Date());error.printStackTrace(w);}catch(Exception ignored){}if(original!=null)original.uncaughtException(thread,error);});}
    private static void copy(InputStream in,OutputStream out,int max)throws IOException{if(in==null)throw new IOException("Cannot open selected file");byte[] buf=new byte[65536];int n,total=0;while((n=in.read(buf))!=-1){total+=n;if(total>max)throw new IOException("File exceeds size limit");out.write(buf,0,n);}}
    static void backup(Context c,OutputStream out)throws IOException{File dir=new File(c.getFilesDir(),"saves");try(ZipOutputStream z=new ZipOutputStream(out)){int count=0;for(String n:SAVES){File f=new File(dir,n);if(!f.isFile())continue;z.putNextEntry(new ZipEntry(n));try(InputStream in=new FileInputStream(f)){copy(in,z,MAX);}z.closeEntry();count++;}if(count==0)throw new IOException("No saves yet");}}
    static void restore(Context c,InputStream in)throws IOException{File dir=new File(c.getFilesDir(),"saves");dir.mkdirs();File stage=new File(c.getCacheDir(),"save-restore");stage.mkdirs();Set<String> seen=new HashSet<>();try{try(ZipInputStream z=new ZipInputStream(in)){ZipEntry e;while((e=z.getNextEntry())!=null){String n=e.getName();if(!Arrays.asList(SAVES).contains(n)||!seen.add(n))throw new IOException("Unexpected or duplicate save entry");File f=new File(stage,n);try(OutputStream out=new FileOutputStream(f)){copy(z,out,MAX);}if(n.equals("PLAYER_A.DAT")&&f.length()!=0x414)throw new IOException("Invalid original save size");if(n.equals("QUICK07.DAT")){try(DataInputStream d=new DataInputStream(new FileInputStream(f))){if(Integer.reverseBytes(d.readInt())!=0x37515447)throw new IOException("Invalid quick save");}}z.closeEntry();}}if(seen.isEmpty())throw new IOException("No supported saves in archive");File old=new File(c.getFilesDir(),"pre-restore-backup.zip");try(OutputStream out=new FileOutputStream(old)){try{backup(c,out);}catch(IOException ignored){}}for(String n:seen)if(!new File(stage,n).renameTo(new File(dir,n)))throw new IOException("Could not restore "+n);}finally{for(String n:SAVES)new File(stage,n).delete();stage.delete();}}
    static void diagnostics(Context c,OutputStream out)throws IOException{try(BufferedWriter w=new BufferedWriter(new OutputStreamWriter(out,java.nio.charset.StandardCharsets.UTF_8))){w.write("GTA Classic Android 0.7 diagnostics\nAndroid "+Build.VERSION.RELEASE+" / SDK "+Build.VERSION.SDK_INT+"\nModel: "+Build.MANUFACTURER+" "+Build.MODEL+"\n");if(Build.VERSION.SDK_INT>=30){ActivityManager am=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);try{for(ApplicationExitInfo e:am.getHistoricalProcessExitReasons(null,0,8))w.write("Exit: "+new Date(e.getTimestamp())+" process="+e.getProcessName()+" reason="+e.getReason()+" status="+e.getStatus()+"\n");}catch(Exception ignored){}}File dir=new File(c.getFilesDir(),"diagnostics");for(String n:new String[]{"native.log","java-crash.log"}){File f=new File(dir,n);if(!f.isFile())continue;w.write("\n--- "+n+" ---\n");try(BufferedReader r=new BufferedReader(new FileReader(f))){String line;int total=0;while((line=r.readLine())!=null&&total<500000){w.write(line);w.newLine();total+=line.length()+1;}}}}}
}
