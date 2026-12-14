package local.marinara.standalone;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.*;
import java.io.*;

public final class Screen extends Service {
    static volatile Bridge target;
    MediaProjection projection;
    ImageReader reader;
    VirtualDisplay display;
    HandlerThread thread;
    volatile long previous;
    volatile boolean pending;
    final Handler main=new Handler(Looper.getMainLooper());
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i==null||i.hasExtra("stop")||target==null){stopSelf();return START_NOT_STICKY;}
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("sharing","Screen sharing",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,Screen.class).putExtra("stop",true),PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,"sharing").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Marinara is sharing your screen").setOngoing(true).setContentText("Tap to stop sharing").setContentIntent(stop)
            .addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
        try{
            startForeground(9,n);
            Intent data=i.getParcelableExtra("consent");
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,data);
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){stopSelf();}},main);
            DisplayMetrics m=getResources().getDisplayMetrics();
            float scale=Math.min(1f,900f/Math.max(m.widthPixels,m.heightPixels));
            int w=Math.max(2,(int)(m.widthPixels*scale)),h=Math.max(2,(int)(m.heightPixels*scale));
            thread=new HandlerThread("Frames");thread.start();
            reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,3);
            reader.setOnImageAvailableListener(this::frame,new Handler(thread.getLooper()));
            display=projection.createVirtualDisplay("Marinara call",w,h,m.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,null);
            if(display==null)stopSelf();
            main.postDelayed(()->{if(previous==0)stopSelf();},15000);
        }catch(Exception e){stopSelf();}
        return START_NOT_STICKY;
    }
    void frame(ImageReader source){
        try(Image image=source.acquireLatestImage()){
            long now=SystemClock.elapsedRealtime();
            if(image==null||pending||now-previous<250)return;
            previous=now;
            Image.Plane plane=image.getPlanes()[0];
            Bitmap padded=Bitmap.createBitmap(plane.getRowStride()/plane.getPixelStride(),image.getHeight(),Bitmap.Config.ARGB_8888);
            padded.copyPixelsFromBuffer(plane.getBuffer());
            Bitmap b=Bitmap.createBitmap(padded,0,0,image.getWidth(),image.getHeight());
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG,72,bytes);b.recycle();if(b!=padded)padded.recycle();
            String data=Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP);
            pending=true;
            main.post(()->{
                Bridge bridge=target;
                if(bridge==null||bridge.key.isEmpty()||!bridge.owner.access.enabled(4)||!bridge.owner.local(bridge.owner.web.getUrl())){
                    stopSelf();return;
                }
                bridge.owner.web.evaluateJavascript("window.__screenFrame?.('"+data+"')",v->pending=false);
            });
        }catch(Exception e){stopSelf();}
    }
    @Override public void onDestroy(){
        if(display!=null)display.release();
        if(reader!=null)reader.close();
        if(thread!=null)thread.quitSafely();
        if(projection!=null)projection.stop();
        Bridge b=target;target=null;
        if(b!=null)b.ended();
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
}
