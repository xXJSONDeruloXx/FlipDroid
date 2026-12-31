import java.io.*;
import java.nio.*;
import java.util.Arrays;

public final class Bridge {
    static void send(java.awt.Frame frame,int key,int action)throws Exception{
        if(key==250){
            if(action==401){
                java.lang.reflect.Method flip=frame.getClass().getDeclaredMethod("toggleHinge");
                flip.setAccessible(true);
                flip.invoke(frame);
            }
            return;
        }
        int widget=key==120?-2:key==121?-3:key==118?-4:key==119?-9:key==105?-20:key==37?-5:key==39?-7:0;
        if(widget!=0){
            java.lang.reflect.Method dispatch=frame.getClass().getDeclaredMethod("dispatchEvent",int.class,int.class);
            dispatch.setAccessible(true);
            dispatch.invoke(null,action==401?-8:-7,widget);
            return;
        }
        if(key!=38&&key!=40){
            java.lang.reflect.Method dispatch=frame.getClass().getDeclaredMethod("dispatchEvent",int.class,int.class);
            dispatch.setAccessible(true);
            dispatch.invoke(null,action==401?-6:-5,key>=65&&key<=90?key+32:key);
            return;
        }
        java.lang.reflect.Method method=frame.getClass().getDeclaredMethod("processCookedKeyEvent",java.awt.event.KeyEvent.class);
        method.setAccessible(true);
        java.awt.EventQueue.invokeAndWait(()->{
            try{
                method.invoke(frame,new java.awt.event.KeyEvent(frame,action,System.currentTimeMillis(),2,key,java.awt.event.KeyEvent.CHAR_UNDEFINED));
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
    public static void start() throws Exception {
        OutputStream output=new FileOutputStream(FileDescriptor.out);
        System.setOut(System.err);
        MappedByteBuffer input=new RandomAccessFile("buttons","rw").getChannel()
            .map(java.nio.channels.FileChannel.MapMode.READ_WRITE,0,8);
        System.setIn(new ByteArrayInputStream(new byte[0]));
        new Thread(()->{
            try {Class.forName("danger.Boot").getMethod("main",String[].class).invoke(null,(Object)new String[0]);}
            catch(Throwable e){e.printStackTrace();System.exit(1);}
        }).start();
        ByteBuffer frame=ByteBuffer.allocate(240*160*4).order(ByteOrder.LITTLE_ENDIAN);
        int[] last=new int[240*160], lcd=last.clone();
        java.lang.reflect.Method capture=null;
        while(true){
            Thread.sleep(33);
            if(input.get(0)==1)continue;
            int key=input.get(1)&255;
            java.awt.Frame[] frames=java.awt.Frame.getFrames();
            if(frames.length==0||!frames[0].isShowing()){output.write(0);continue;}
            if(key!=0){
                input.put(1,(byte)0);
                send(frames[0],key,401);
                Thread.sleep(55);
                send(frames[0],key,402);
            }
            if(capture==null)capture=Class.forName("net.java.openjdk.cacio.ctc.CTCScreen").getMethod("getCurrentScreenRGB");
            int[] pixels=(int[])capture.invoke(null);
            if(pixels==null){output.write(0);continue;}
            for(int y=0;y<160;y++)System.arraycopy(pixels,(155+y)*400+105,lcd,y*240,240);
            if(Arrays.equals(last,lcd)){output.write(0);continue;}
            System.arraycopy(lcd,0,last,0,last.length);
            frame.asIntBuffer().put(last);
            output.write(1);
            output.write(frame.array());
        }
    }
}
