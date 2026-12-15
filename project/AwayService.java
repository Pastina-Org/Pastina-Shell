package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.File;

public final class AwayService extends Service {
    static boolean running;
    private static final String KEY="keepMarinaraRunning";
    private PowerManager.WakeLock cpu;

    private final Handler monitor=new Handler(Looper.getMainLooper());
    private final Runnable checkServer=new Runnable(){
        @Override public void run(){
            if(Engine.child==null||!Engine.child.isAlive()){
                ReplyAlerts alerts=MessageActions.current;
                if(alerts!=null)alerts.trace("Background service stopping · server exited");
                stopSelf();
                return;
            }
            cpu.acquire(15*60*1000L);
            monitor.postDelayed(this,5*60*1000L);
        }
    };

    static boolean enabled(Context context){
        return context.getSharedPreferences("access",0).getBoolean(KEY,false);
    }

    static void configure(ReplyAlerts alerts){
        Main host=alerts.host;
        if(enabled(host)){
            alerts.access.prefs.edit().putBoolean(KEY,false).apply();
            host.stopService(new Intent(host,AwayService.class));
            alerts.settings();
            return;
        }
        new ShellMenu(host).setTitle("Keep Marinara running?")
            .setMessage("Keep the local server awake while the screen is off or Pastina is removed from Recents. This increases battery use. Autonomous chats can use paid API credits. A persistent notification shows when the service is active. Stop and exit ends this session.")
            .setPositiveButton("Enable",(d,w)->{
                alerts.access.prefs.edit().putBoolean(KEY,true).apply();
                ensure(host);
                alerts.settings();
            }).setNegativeButton("Cancel",null).show();
    }

    static void ensure(Main host){
        if(running||!enabled(host)||Engine.child==null||!Engine.child.isAlive()||Engine.token==null)return;
        try{host.startForegroundService(new Intent(host,AwayService.class));}
        catch(RuntimeException e){
            host.access.replies.trace("Background start failed · "+e.getClass().getSimpleName());
            host.access.toastMessage("Could not start background service.");
        }
    }

    @Override public IBinder onBind(Intent intent){return null;}

    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(!enabled(this)){stopSelf();return START_NOT_STICKY;}
        if(running)return START_STICKY;
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("away","Background server",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,71,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        Notification notification=new Notification.Builder(this,"away")
            .setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("Marinara server running")
            .setContentText("Tap to open Pastina Shell").setContentIntent(open).setOngoing(true).build();
        if(MessageActions.current==null)new Access(getApplicationContext());
        ReplyAlerts alerts=MessageActions.current;
        try{
            startForeground(71,notification);
            cpu=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Pastina:Away");
            cpu.setReferenceCounted(false);
            cpu.acquire(15*60*1000L);
            monitor.postDelayed(checkServer,5*60*1000L);
        }catch(RuntimeException e){
            alerts.trace("Background service failed · "+e.getClass().getSimpleName());
            stopSelf();
            return START_NOT_STICKY;
        }
        running=true;
        alerts.trace("Background service started · restart="+(intent==null));
        if(intent==null){
            Context context=getApplicationContext();
            Main.worker.execute(()->{
                try{
                    if(new File(context.getNoBackupFilesDir(),"import/pending").exists())throw new IllegalStateException();
                    Engine.resumeServer(context);
                    alerts.handler.post(()->alerts.trace("Background server restored"));
                }catch(Exception e){
                    alerts.handler.post(()->alerts.trace("Background restore failed · "+e.getClass().getSimpleName()));
                    stopSelf(id);
                }
            });
        }
        return START_STICKY;
    }

    @Override public void onDestroy(){
        running=false;
        monitor.removeCallbacks(checkServer);
        if(cpu!=null&&cpu.isHeld())cpu.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        ReplyAlerts alerts=MessageActions.current;
        if(alerts!=null){
            alerts.trace("Background service stopped");
            if(alerts.host==null)alerts.close();
        }
        super.onDestroy();
    }
}
