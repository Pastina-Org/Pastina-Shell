package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.os.*;

public final class CallService extends Service {
    static Bridge call;
    static boolean running;
    static final String CHANNEL = "marinara_calls";
    static final int ID = 407;

    static final String[] layouts={
        "1 · Build 35 original",
        "2 · Conversation with custom rows",
        "3 · Custom compact, native expanded",
        "4 · Native compact, custom expanded",
        "5 · Native conversation",
        "6 · Android call with custom row",
        "7 · Native Android call"
    };
    static int count(){return Build.VERSION.SDK_INT>=31?layouts.length:5;}
    static int layout(Main owner){
        int n=owner.access.prefs.getInt("callLayout",0);
        return n>=0&&n<count()?n:0;
    }

    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean pulsePending;
    private static final String SHORTCUT="pastina-current-call";
    private android.graphics.Bitmap source;
    private Person caller;
    private boolean published;

    private void clearShortcut(){
        if(Build.VERSION.SDK_INT>=30&&published){
            try{
                getSystemService(android.content.pm.ShortcutManager.class)
                    .removeLongLivedShortcuts(java.util.Collections.singletonList(SHORTCUT));
            }catch(RuntimeException e){android.util.Log.w("Pastina","Call shortcut cleanup failed",e);}
        }
        published=false;
        source=null;
        caller=null;
    }

    private void applyCaller(Notification.Builder builder,Bridge bridge,String name,String phase){
        if(bridge.callIcon==null){
            clearShortcut();
            builder.setStyle(new Notification.DecoratedCustomViewStyle());
            return;
        }
        if(source!=bridge.callIcon||caller==null||!name.equals(caller.getName())){
            clearShortcut();
            source=bridge.callIcon;
            android.graphics.drawable.Icon icon=android.graphics.drawable.Icon.createWithBitmap(
                ConversationAlert.roundPortrait(source));
            caller=new Person.Builder().setKey(SHORTCUT).setName(name).setIcon(icon).build();
            if(Build.VERSION.SDK_INT>=30){
                try{
                    android.content.pm.ShortcutInfo info=new android.content.pm.ShortcutInfo.Builder(this,SHORTCUT)
                        .setShortLabel(name).setIcon(icon).setPerson(caller).setLongLived(true)
                        .setIntent(new Intent(this,Main.class).setAction(Intent.ACTION_VIEW)).build();
                    getSystemService(android.content.pm.ShortcutManager.class).pushDynamicShortcut(info);
                    published=true;
                }catch(RuntimeException e){android.util.Log.w("Pastina","Call shortcut unavailable",e);}
            }
        }
        if(published)builder.setShortcutId(SHORTCUT);
        builder.setStyle(new Notification.MessagingStyle(new Person.Builder().setName("You").build())
            .setGroupConversation(false).addMessage(phase,bridge.callStarted,caller));
    }
    private final Runnable pulse=new Runnable(){
        @Override public void run(){
            Bridge bridge=call;
            if(!running||bridge==null)return;
            if(!pulsePending&&bridge.owner.web!=null){
                pulsePending=true;
                bridge.owner.web.evaluateJavascript("window.__pastinaCallPulse?.()",result->pulsePending=false);
            }
            handler.postDelayed(this,bridge.callState==2?400:60);
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        Bridge bridge = call;
        if (bridge == null || intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        String action = intent.getAction();
        if (action == null) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Marinara calls", NotificationManager.IMPORTANCE_LOW));
            try {
                render(bridge);
                running = true;
                if(bridge.owner.web!=null&&bridge.owner.local(bridge.owner.web.getUrl()))
                    bridge.owner.web.evaluateJavascript("window.__pastinaContinueCall?.(true,"+bridge.owner.access.prefs.getBoolean("firstUnmute",false)+")",null);
                handler.removeCallbacks(pulse);
                handler.post(pulse);
            } catch (SecurityException | IllegalStateException e) {
                bridge.owner.access.toastMessage("Could not start the background call.");
                bridge.stopCall();
            }
        } else if (running && bridge.callToken.equals(intent.getStringExtra("call"))) {
            if("nextLayout".equals(action)){
                if(bridge.owner.access.prefs.getBoolean("compareCalls",false)){
                    int next=(layout(bridge.owner)+1)%count();
                    bridge.owner.access.prefs.edit().putInt("callLayout",next).apply();
                    render(bridge);
                }
            }else bridge.callAction(action);
        }
        return START_NOT_STICKY;
    }

    private PendingIntent action(Bridge bridge, String name, int request) {
        Intent intent = new Intent(this, CallService.class).setAction(name)
            .setData(android.net.Uri.parse("pastina-call:" + bridge.callToken))
            .putExtra("call", bridge.callToken);
        return PendingIntent.getService(this, request, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    private int resource(String type,String name){
        return getResources().getIdentifier(name,type,getPackageName());
    }

    private void render(Bridge bridge){
        try{
            startForeground(ID,notification(bridge,layout(bridge.owner)));
        }catch(IllegalArgumentException | IllegalStateException error){
            android.util.Log.w("Pastina","Call layout rejected",error);
            bridge.owner.access.prefs.edit().putInt("callLayout",0).apply();
            startForeground(ID,notification(bridge,0));
            bridge.owner.access.toastMessage("Call layout rejected. Restored the original.");
        }
    }

    private Notification notification(Bridge bridge,int mode) {
        boolean compare=bridge.owner.access.prefs.getBoolean("compareCalls",false);
        PendingIntent next=compare?action(bridge,"nextLayout",3):null;
        PendingIntent open=PendingIntent.getActivity(this,ID,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        android.widget.RemoteViews row=new android.widget.RemoteViews(getPackageName(),resource("layout","call_row"));
        String name=bridge.callName.isEmpty()?"Marinara":bridge.callName;
        boolean muted=bridge.callState==2;
        String phase=bridge.callPhase;
        if(muted)phase="Responding".equals(phase)?"Reply · Muted":"Muted";
        else if(phase.isEmpty())phase="Live";

        long base=SystemClock.elapsedRealtime()-(System.currentTimeMillis()-bridge.callStarted);
        int mic=resource("id","mic");
        String icon=muted?"muted":"Speaking".equals(phase)?"speaking":"Responding".equals(phase)?"responding":"listen";
        PendingIntent toggle=action(bridge,muted?"unmute":"mute",1);
        PendingIntent hangup=action(bridge,"hangup",2);
        android.widget.RemoteViews big=compare?new android.widget.RemoteViews(getPackageName(),resource("layout","call_compare")):row;
        if(compare){
            big.setTextViewText(resource("id","compare"),"Layout "+(mode+1)+" of "+count()+"    ·    Next layout →");
            big.setOnClickPendingIntent(resource("id","compare"),next);
        }
        for(android.widget.RemoteViews view:compare?new android.widget.RemoteViews[]{row,big}:new android.widget.RemoteViews[]{row}){
            view.setTextViewText(resource("id","caller"),name);
            view.setChronometer(resource("id","phase"),base,phase+"  %s",true);
            view.setImageViewResource(mic,resource("drawable",icon));
            view.setViewVisibility(mic,bridge.callState==3?android.view.View.GONE:android.view.View.VISIBLE);
            view.setContentDescription(mic,muted?"Unmute":"Mute");
            view.setOnClickPendingIntent(mic,toggle);
            view.setOnClickPendingIntent(resource("id","end"),hangup);
        }
        Notification.Builder builder=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call).setColor(0xff16834a)
            .setContentTitle(name).setContentText(phase)
            .setWhen(bridge.callStarted).setUsesChronometer(true).setShowWhen(true)
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_CALL).setVisibility(Notification.VISIBILITY_PRIVATE);
        applyCaller(builder,bridge,name,phase);
        if(compare)builder.setSubText("Layout "+(mode+1)+(caller==null?" · No portrait":published?"":" · No shortcut"));
        if(caller==null)mode=0;
        boolean nativeCall=mode>=5;
        if(mode>=1&&mode<=4)builder.setCategory(Notification.CATEGORY_MESSAGE);
        if(mode==1||mode==2)builder.addPerson(caller);
        if(mode<=2||mode==5)builder.setCustomContentView(row);
        if(mode==0||mode==1||mode==3)builder.setCustomBigContentView(big);
        if(nativeCall&&Build.VERSION.SDK_INT>=31)
            builder.setStyle(Notification.CallStyle.forOngoingCall(caller,hangup));
        if(caller!=null){
            if(bridge.callState!=3)builder.addAction(new Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this,resource("drawable",icon)),
                muted?"Unmute":"Mute",toggle).build());
            if(!nativeCall)builder.addAction(new Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this,resource("drawable","receiver")),
                "Hang up",hangup).build());
        }
        if(compare&&mode!=0&&mode!=1&&mode!=3)
            builder.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_media_next),
                "Next layout ("+(mode+1)+")",next).build());
        return builder.build();
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(pulse);
        if (call == null) running = false;
        clearShortcut();
        super.onDestroy();
    }
}
