package io.github.jsonderulo.flipdroid;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.zip.*;

public final class Player extends Activity {
    LinearLayout root;
    File dir;
    TextView status;
    ImageView screen;
    volatile Process child;
    volatile boolean paused;
    boolean busy;
    volatile int generation;
    final Queue<Integer> keys=new ConcurrentLinkedQueue<>();
    static final int BLUE=0xff9dcaff, BG=0xff101626;

    int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    TextView label(String text,int size,int color){
        TextView v=new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    TextView button(String title,Runnable click){
        TextView t=label(title,16,Color.WHITE);
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(0xff253858);
        t.setBackground(bg);
        t.setOnClickListener(v->click.run());
        t.setOnTouchListener((v,e)->{bg.setColor(e.getAction()==0?0xff437dc1:0xff253858);return false;});
        return t;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        dir=new File(getFilesDir(),"runtime");
        root=new LinearLayout(this);
        root.setBackgroundColor(BG);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(10)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                dp(10)+i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        setContentView(root);
        menu("");
    }
    void stop(){
        generation++;
        if(child!=null)child.destroyForcibly();
        child=null;
        keys.clear();
        root.setKeepScreenOn(false);
    }
    void menu(String message){
        stop();
        busy=false;
        root.removeAllViews();
        root.addView(label("FlipDroid",32,Color.WHITE),-1,dp(55));
        root.addView(label("DANGER    /    HIPTOP  3.4",14,BLUE),-1,dp(44));
        boolean ready=dir.isDirectory();
        root.addView(button(ready?"Start Sidekick":"Import Sidekick.zip",()->{
            if(ready)start();
            else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),1);
        }),Math.min(dp(310),getResources().getDisplayMetrics().widthPixels-dp(48)),dp(56));
        status=label(message.isEmpty()?(ready?"Offline  ·  SDK build 155053":"Use pack.py with your local Hiptop SDK and Android Java runtime."):message,14,0xffbac9e3);
        status.setPadding(dp(12),dp(14),dp(12),0);
        root.addView(status,-1,-2);
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null||busy)return;
        busy=true;
        root.removeAllViews();
        root.setKeepScreenOn(true);
        root.addView(label("Verifying Sidekick…",20,BLUE),-1,-1);
        new Thread(()->{
            try{
                install(data.getData());
                runOnUiThread(()->{if(!isDestroyed()){busy=false;start();}});
            }catch(Exception e){runOnUiThread(()->{if(!isDestroyed())menu("Import failed. "+e);});}
        }).start();
    }
    void install(Uri uri)throws Exception{
        File stage=new File(getFilesDir(),"pending");
        byte[] buf=new byte[65536];
        long total=0;
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(getContentResolver().openInputStream(uri)));
            BufferedReader list=new BufferedReader(new InputStreamReader(getAssets().open("checksums")))){
            String line;
            while((line=list.readLine())!=null){
                String name=line.substring(65);
                ZipEntry entry=z.getNextEntry();
                if(entry==null||!name.equals(entry.getName()))throw new IOException("Choose the ZIP created by pack.py");
                File file=new File(stage,name);
                file.getParentFile().mkdirs();
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                try(OutputStream out=new FileOutputStream(file)){
                    int n;
                    while((n=z.read(buf))!=-1){
                        if(isDestroyed()||(total+=n)>220000000L)throw new IOException("Interrupted or oversized import");
                        hash.update(buf,0,n);
                        out.write(buf,0,n);
                    }
                }
                StringBuilder hex=new StringBuilder();
                for(byte v:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",v&255));
                if(!line.startsWith(hex.toString()))throw new IOException("Unexpected version of "+name);
            }
            if(z.getNextEntry()!=null||!stage.renameTo(dir))throw new IOException("Could not finish setup");
        }
    }

    void start(){
        int id=++generation;
        root.removeAllViews();
        root.setKeepScreenOn(true);
        screen=new ImageView(this);
        screen.setScaleType(ImageView.ScaleType.FIT_CENTER);
        status=label("Starting Sidekick…",14,BLUE);
        root.addView(status,-1,dp(30));
        root.addView(screen,new LinearLayout.LayoutParams(-1,0,1));
        row(new String[]{"Jump","▲","Select","▼","Back"},new int[]{119,38,120,40,121});
        row(new String[]{"Menu","◀","Stop","▶","Flip"},new int[]{118,37,0,39,250});
        new Thread(()->run(id)).start();
    }
    void row(String[] labels,int[] codes){
        LinearLayout row=new LinearLayout(this);
        root.addView(row,-1,dp(52));
        for(int i=0;i<codes.length;i++){
            int code=codes[i];
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);
            p.setMargins(dp(2),dp(3),dp(2),dp(3));
            row.addView(button(labels[i],()->{if(code==0)menu("");else tap(code);}),p);
        }
    }
    void tap(int key){if(keys.size()<32)keys.add(key);}
    void run(int id){
        File log=new File(getFilesDir(),"session.log");
        Process proc=null;
        try{
            try(InputStream in=getAssets().open("Bridge.class");OutputStream out=new FileOutputStream(new File(dir,"Bridge.class"))){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1)out.write(buf,0,n);
            }
            String lib=getApplicationInfo().nativeLibraryDir;
            String base=dir+"/lib/aarch64",ld=base+":"+base+"/server:"+base+"/jli";
            ProcessBuilder pb=new ProcessBuilder(lib+"/libflip.so",
                "-Xmx256m",
                "-Djava.home="+dir,
                "-Djava.io.tmpdir="+dir,
                "-Duser.home="+dir,
                "-Xbootclasspath:"+dir+"/lib/rt.jar:"+dir+"/lib/resources.jar:"+dir+"/lib/jce.jar:"+dir+"/lib/jsse.jar:"+dir+"/cacio-androidnw-1.10-SNAPSHOT.jar:"+dir+"/cacio-shared-1.10-SNAPSHOT.jar",
                "-Dsun.boot.library.path="+dir+"/lib/aarch64",
                "-Djava.library.path="+ld,
                "-Djava.awt.headless=false",
                "-Dcacio.managed.screensize=400x360",
                "-Dcacio.font.fontmanager=sun.awt.X11FontManager",
                "-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler",
                "-Dawt.toolkit=net.java.openjdk.cacio.ctc.CTCToolkit",
                "-Djava.awt.graphicsenv=net.java.openjdk.cacio.ctc.CTCGraphicsEnvironment",
                "-Djava.class.path=library.jar:simulator.jar:.");
            Map<String,String> env=pb.environment();
            env.put("JAVA_HOME",dir.toString());
            env.put("TMPDIR",dir.toString());
            env.put("HOME",dir.toString());
            env.put("LD_LIBRARY_PATH",ld);
            env.put("POJAV_NATIVEDIR",lib);
            MappedByteBuffer buttons;
            try(RandomAccessFile f=new RandomAccessFile(new File(dir,"buttons"),"rw")){
                f.setLength(8);
                f.writeLong(0);
                buttons=f.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_WRITE,0,8);
            }
            proc=pb.directory(dir).redirectError(log).start();
            if(id!=generation)return;
            child=proc;
            DataInputStream input=new DataInputStream(new BufferedInputStream(proc.getInputStream()));
            byte[] raw=new byte[240*160*4];
            int[] pixels=new int[240*160];
            IntBuffer ints=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
            while(id==generation){
                buttons.put(0,(byte)(paused?1:0));
                if(paused){Thread.sleep(100);continue;}
                if(buttons.get(1)==0){
                    Integer key=keys.poll();
                    if(key!=null)buttons.put(1,key.byteValue());
                }
                int flag=input.readUnsignedByte();
                if(flag==1){
                    input.readFully(raw);
                    ints.position(0);ints.get(pixels);
                    for(int i=0;i<pixels.length;i++)pixels[i]|=0xff000000;
                    Bitmap bitmap=Bitmap.createBitmap(pixels,240,160,Bitmap.Config.ARGB_8888);
                    runOnUiThread(()->{if(id==generation){
                        status.setText("HIPTOP   /   3.4");
                        screen.setImageBitmap(bitmap);
                    }});
                }else if(flag!=0)throw new IOException("Invalid frame "+flag);
            }
        }catch(Exception e){
            android.util.Log.e("FlipDroid","Run failed",e);
            String reason=e.toString();
            try(BufferedReader r=new BufferedReader(new FileReader(log))){
                String line;
                while((line=r.readLine())!=null){
                    if(line.contains("Error")||line.contains("dlopen")||line.contains("Exception in thread \"main\"")){
                        reason=line;
                    }
                }
            }catch(IOException ignored){}
            String message=reason;
            android.util.Log.e("FlipDroid",message);
            runOnUiThread(()->{if(id==generation)menu(message);});
        }finally{if(proc!=null)proc.destroyForcibly();}
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(child!=null){
            int code=event.getKeyCode(),k=0;
            switch(code){
                case 19:k=38;break;case 20:k=40;break;case 21:k=37;break;case 22:k=39;break;
                case 23:case 96:case 66:k=120;break;case 97:case 4:k=121;break;
                case 99:k=118;break;case 100:k=119;break;case 62:k=32;break;case 67:k=8;break;
                default:if(code>=29&&code<=54)k=code-29+65;if(code>=7&&code<=16)k=code-7+48;
            }
            if(k!=0){if(event.getAction()==0)tap(k);return true;}
        }
        return super.dispatchKeyEvent(event);
    }
    @Override protected void onStop(){paused=true;super.onStop();}
    @Override protected void onStart(){super.onStart();paused=false;}
    @Override protected void onDestroy(){stop();super.onDestroy();}
}
