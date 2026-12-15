package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

final class ReplyAlerts {
    Access access;
    final Context context;
    final MessageActions actions;
    ChatOptions chats;
    boolean detailed(){return access.prefs.getBoolean("detailed",false);}
    void detailMode(boolean enabled){
        File marker=new File(context.getFilesDir(),"pastina-detailed");
        try{
            if(enabled)marker.createNewFile();
            else Files.deleteIfExists(marker.toPath());
        }catch(IOException e){access.toastMessage("Could not change notification mode.");return;}
        access.prefs.edit().putBoolean("detailed",enabled).apply();
        if(!enabled){
            ConversationAlert.clear(host);
            actions.targets.clear();
            for(String key:access.prefs.getAll().keySet())if(key.startsWith("mute."))chats.clear(key.substring(5));
            for(String tag:latest.keySet())access.manager.cancel(tag,1);
            latest.clear();
        }
    }
    Main host;
    final FileObserver observer;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final Map<String,Reply> latest=new LinkedHashMap<>();
    final Handler handler=new Handler(Looper.getMainLooper());
    boolean paused=true,closed;
    long lastBeat=SystemClock.elapsedRealtime(),lastAwake=SystemClock.uptimeMillis();
    final Runnable heartbeat=new Runnable(){
        public void run(){
            long now=SystemClock.elapsedRealtime(),awake=SystemClock.uptimeMillis();
            trace("Android observer heartbeat · serverAlive="+(Engine.child!=null&&Engine.child.isAlive())+" · service="+AwayService.running+" · background="+paused+" · elapsed="+(now-lastBeat)+"ms · awake="+(awake-lastAwake)+"ms · idle="+context.getSystemService(android.os.PowerManager.class).isDeviceIdleMode());
            lastBeat=now;lastAwake=awake;
            handler.postDelayed(this,600000);
        }
    };
    void trace(String event){
        android.content.SharedPreferences log=context.getSharedPreferences("away-diagnostic",0);
        String history=log.getString("history","")+java.time.Instant.now()+" "+event+"\n";
        if(history.length()>40000)history=history.substring(history.indexOf('\n',history.length()-40000)+1);
        log.edit().putString("history",history).apply();
    }
    String lastAway="No autonomous reply received in this app session.";

    void awayStatus(Reply reply,String status){
        if(reply.autonomous)trace(reply.source+" · "+status);
        if(reply.autonomous)lastAway=java.text.DateFormat.getDateTimeInstance().format(new Date())+" · "+status;
    }

    String status(){
        NotificationManager manager=context.getSystemService(NotificationManager.class);
        NotificationChannel channel=manager.getNotificationChannel(Access.channel);
        String channelState=channel==null?"Not created yet":channel.getImportance()==NotificationManager.IMPORTANCE_NONE?"Blocked":"Enabled";
        return "Android notifications: "+(access.enabled(3)?"Allowed":"Off")+
            "\nMarinara mobile alerts: "+(access.prefs.getBoolean("conversationMobile",false)?"On":"Off")+
            "\nMarinara replies channel: "+channelState+"\n\n"+lastAway+"\n\n"+context.getSharedPreferences("away-diagnostic",0).getString("history","");
    }

    static final class Reply {
        String id,name,tag,preview,avatar,source;
        boolean autonomous,posted,conversation;
        long received=SystemClock.elapsedRealtime();
    }

    static ReplyAlerts attach(Access access){
        ReplyAlerts existing=MessageActions.current;
        if(existing==null)return new ReplyAlerts(access);
        existing.bind(access);
        return existing;
    }

    void bind(Access next){
        access=next;
        host=next.host;
        paused=true;
        chats=new ChatOptions(next);
    }

    private ReplyAlerts(Access access){
        context=access.context;
        bind(access);
        actions=new MessageActions(this);
        File dir=context.getFilesDir();
        observer=new FileObserver(dir.getPath(),FileObserver.MOVED_TO){
            public void onEvent(int event,String path){
                if("notification-result".equals(path)){
                    File result=new File(dir,path);
                    try{
                        JSONObject status=new JSONObject(Engine.read(result));
                        String id=status.getString("id"),error=status.getString("error");
                        handler.post(()->actions.finishAction(id,error));
                    }catch(Exception ignored){}finally{result.delete();}
                    return;
                }
                if("debug-result".equals(path)){
                    File result=new File(dir,path);
                    try{
                        String[] fields=Engine.read(result).split(" ",2);
                        if(fields.length==2)handler.post(()->actions.finish(fields[0],false,"",fields[1].equals("ok")?"":fields[1]));
                    }catch(Exception ignored){}finally{result.delete();}
                    return;
                }
                if(path==null||!path.matches("reply-[0-9a-f]{32}"))return;
                File file=new File(dir,path);
                try{
                    if(!Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS)||file.length()>8192)return;
                    JSONObject data=new JSONObject(Engine.read(file));
                    Reply r=new Reply();
                    r.id=data.getString("id");
                    r.tag="marinara-chat-"+data.getString("chat");
                    r.name=data.getString("name");
                    r.preview=data.optString("preview");
                    r.avatar=data.optString("avatar");
                    r.conversation=data.optBoolean("conversation");
                    r.autonomous=data.optBoolean("auto");
                    r.source=data.optString("source","unknown");
                    handler.post(()->receive(r));
                }catch(Exception ignored){handler.post(()->trace("Reply event could not be read"));}finally{file.delete();}
            }
        };
        observer.startWatching();
        trace("Android reply observer started");
        handler.postDelayed(heartbeat,600000);
    }

    void close(){
        closed=true;
        if(MessageActions.current==this){MessageActions.current=null;actions.reset();}
        observer.stopWatching();
        handler.removeCallbacksAndMessages(null);
        worker.shutdownNow();
    }

    void settings(){
        String[] menu={"Keep Marinara running · "+(AwayService.enabled(context)?"On":"Off"),"Notifications · "+(access.enabled(3)?"On":"Off"),"Customizable notifications · "+(detailed()?"On":"Off"),"Chat popups · Android settings  ›","Message appearance  ›","Mute active chat","Muted chats  ›","Notification mute duration · "+chats.times[access.prefs.getInt("duration",1)]};
        new ShellMenu(host).setTitle("Notifications")
            .setItems(detailed()?menu:Arrays.copyOf(menu,4),(d,index)->{
                if(index==0){AwayService.configure(this);return;}
                int i=index-1;
                if(i==0)access.ask(3);
                else if(i==2)chats.popup();
                else if(i==3)appearance();
                else if(i==4)chats.active();
                else if(i==5)chats.manage();
                else if(i==6)chats.duration(null,null);
                else if(detailed()){detailMode(false);settings();}
                else new ShellMenu(host).setTitle("Enable detailed notifications?")
                    .setMessage("Pastina Shell builds these alerts from messages saved by Marinara’s server. They replace Marinara’s default alerts and can show message previews and character portraits. You can reply directly from an alert. Anyone who can see your notifications may see these details.")
                    .setPositiveButton("Enable",(dialog,w)->{detailMode(true);if(detailed())appearance();})
                    .setNegativeButton("Cancel",null).show();
            }).setNegativeButton("Close",null).show();
    }
    void appearance(){
        String[] labels={"Character portrait","Message preview","Character name first"};
        String[] keys={"portrait","preview","nameFirst"};
        boolean[] checked=new boolean[3];
        for(int i=0;i<3;i++)checked[i]=access.prefs.getBoolean(keys[i],false);
        new ShellMenu(host).setTitle("Notifications")
            .setMultiChoiceItems(labels,checked,(d,i,value)->{
                access.prefs.edit().putBoolean(keys[i],value).apply();
                if(i==0&&!value)ConversationAlert.clear(host);
            })
            .setNeutralButton("Back",(d,w)->settings())
            .setPositiveButton("Done",null).show();
    }

    void receive(Reply r){
        if(closed)return;
        awayStatus(r,"Received by Android · background="+paused);
        if(!paused&&host.web!=null&&host.local(host.web.getUrl()))
            host.web.evaluateJavascript("window.__pastinaRefresh?.()",null);
        if(!access.enabled(3)){awayStatus(r,"Android notifications off");return;}
        if(!detailed()&&!r.autonomous)return;
        Reply previous=latest.get(r.tag);
        if(previous!=null&&previous.id.equals(r.id))return;
        latest.put(r.tag,r);
        if(latest.size()>64)latest.remove(latest.keySet().iterator().next());
        handler.postDelayed(()->latest.remove(r.tag,r),120000);
        if(r.tag.equals(actions.uiTest))return;
        if(r.autonomous){
            if(!paused&&host.hasWindowFocus())awayStatus(r,"Marinara was in the foreground");
            else if(!access.prefs.getBoolean("conversationMobile",false))awayStatus(r,"Marinara mobile alerts off");
            else if(chats.muted(r.tag))awayStatus(r,"Chat muted");
            else awayStatus(r,"Handed to Android notifications");
        }
        if((paused||!host.hasWindowFocus())&&access.prefs.getBoolean(r.autonomous?"conversationMobile":"generationMobile",false)){
            if(detailed())show(r,null);
            else if(!r.posted){r.posted=true;access.notifyUser("New message from "+r.name,r.tag);}
        }
    }

    void fromWeb(String title,String tag){
        trace("WebView requested a notification · background="+paused);
        if(!detailed()||tag==null||!tag.startsWith("marinara-chat-")){access.notifyUser(title,tag);return;}
        handler.postDelayed(()->{
            Reply r=latest.get(tag);
            if(r!=null&&SystemClock.elapsedRealtime()-r.received<120000)show(r,title);
            else access.notifyUser(title,tag);
        },350);
    }

    Bitmap portrait(String path){
        String filename=android.net.Uri.parse(path).getLastPathSegment();
        if(!path.startsWith("/api/avatars/file/")||filename==null||!filename.matches("[a-zA-Z0-9_.-]+"))return null;
        File file=new File(context.getFilesDir(),"data/avatars/"+filename);
        if(!Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS))return null;
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getPath(),opts);
        opts.inJustDecodeBounds=false;opts.inSampleSize=1;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>320)opts.inSampleSize*=2;
        return BitmapFactory.decodeFile(file.getPath(),opts);
    }

    void show(Reply r,String original){
        if(!detailed()||r.posted||closed||!access.enabled(3))return;
        r.posted=true;
        worker.execute(()->{
            Bitmap image=null;
            if(access.prefs.getBoolean("portrait",false)){
                try{image=portrait(r.avatar);}catch(RuntimeException ignored){}
            }
            Bitmap icon=image;
            handler.post(()->{
                if(closed||latest.get(r.tag)!=r||!access.enabled(3))return;
                boolean first=access.prefs.getBoolean("nameFirst",false);
                String title=first?r.name:original!=null?original:"New message from "+r.name;
                String body=first?"New message from "+r.name+" in Marinara Engine.":"Open Marinara to read it.";
                if(access.prefs.getBoolean("preview",false)&&!r.preview.isEmpty())body=r.preview;
                access.postReply(title,r.tag,body,access.prefs.getBoolean("portrait",false)?icon:null);
            });
        });
    }
}
