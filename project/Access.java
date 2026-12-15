package local.marinara.standalone;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import java.util.*;

final class Access {
    final Main host;
    final Context context;
    final ReplyAlerts replies;
    final SharedPreferences prefs;
    final NotificationManager manager;
    static final String channel="marinara.replies";
    final String[] perms={"","android.permission.RECORD_AUDIO","android.permission.CAMERA","android.permission.POST_NOTIFICATIONS"};
    final String[] titles={"Bash","Microphone","Camera","Notifications","Screen sharing"};
    final String[] detail={
        "Mari will be able to run commands with Pastina’s permissions. She can read or change Marinara files, chats, and saved API keys and send data over the network. This doesn’t give her access to other apps’ private data.\n\nPastina will back up your Marinara data first and keep the two latest compressed copies. You can turn Bash off at any time. It resets when the server restarts.",
        "Use voice input for Calls and dictation. Depending on your settings, audio may be sent to a transcription provider. Listening to spoken replies alone does not need a microphone.",
        "Allow video input in Calls. Camera images may be shared with the model you select.",
        "Show alerts when Marinara is in the background. Select the mobile alerts you want in Marinara’s notification settings. Alerts require the app and server to remain running.",
        "Let Calls request a screen share. Android asks you to choose what to share each time. Visible text, passwords or other private information may reach your model provider. No system audio is shared."
    };
    boolean busy,returning;
    int awaiting=-1;
    String last="";
    long lastAt;
    Access(Context a){
        context=a.getApplicationContext();
        host=a instanceof Main?(Main)a:null;prefs=a.getSharedPreferences("access",0);
        manager=a.getSystemService(NotificationManager.class);
        replies=ReplyAlerts.attach(this);
    }
    boolean allowed(int id){
        if(id==4)return true;
        if(id==3){
            NotificationChannel ch=manager.getNotificationChannel(channel);
            return manager.areNotificationsEnabled() && (ch==null||ch.getImportance()!=0);
        }
        return host.checkSelfPermission(perms[id])==0;
    }
    boolean enabled(int id){
        return id==0?Engine.bash:prefs.getBoolean("on"+id,false)&&allowed(id);
    }
    String permission(){return enabled(3)?"granted":prefs.getBoolean("asked3",false)?"denied":"default";}
    void settings(boolean notifications){
        Intent i=notifications?new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,host.getPackageName()):
            new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+host.getPackageName()));
        host.startActivity(i);
    }
    BashBackup pending;
    AlertDialog progress;
    void cancelBackup(){
        if(pending!=null)pending.cancelled=true;
        if(progress!=null)progress.dismiss();
    }
    void prepareBash(){
        if(pending!=null)return;
        java.lang.Process server=Engine.child;
        BashBackup job=new BashBackup(host.backupFolder(),Engine.origin,Engine.token);
        pending=job;
        progress=new ShellMenu(host).setTitle("Backing up Marinara…")
            .setMessage("Bash stays off until Pastina verifies the backup. Keep Pastina open.")
            .setNegativeButton("Cancel",(d,w)->job.cancelled=true)
            .setOnCancelListener(d->job.cancelled=true).show();
        Main.worker.execute(()->{
            String reason=null;
            try{job.create();}
            catch(Exception e){
                reason="Pastina couldn’t verify a complete backup. Check free space and finish any active transfers before trying again.";
                if(e instanceof java.io.IOException&&"Marinara skipped files".equals(e.getMessage()))
                    reason="Marinara skipped files. Wait for edits or uploads to finish and try again.";
            }
            String message=reason;
            host.runOnUiThread(()->{
                pending=null;
                if(host.isFinishing()||host.isDestroyed())return;
                progress.dismiss();progress=null;
                if(job.cancelled||host.closing||host.web==null||server!=Engine.child||Engine.bash)return;
                if(message!=null){
                    new ShellMenu(host).setTitle("Bash remains off").setMessage(message)
                        .setPositiveButton("Close",null).show();
                    return;
                }
                try{
                    Engine.toggle(true);
                    Main.worker.execute(()->Engine.publishGuide(host.getApplicationContext()));
                    toastMessage("Backup saved. Mari’s Bash access is on.");
                }catch(Exception e){toastMessage("Server unavailable. Bash remains off.");}
                sync();
            });
        });
    }
    void ask(int id){
        if(id==0&&pending!=null){toastMessage("Finishing the previous backup. Bash is off.");return;}
        if(busy||awaiting>=0||host.isFinishing()||host.isDestroyed())return;
        boolean active=enabled(id);
        busy=true;
        String off=id==0?"Stop current Bash commands and block new ones for this session. This cannot undo previous changes.":
            id==4?"End screen sharing and block new sharing requests.":
            id==3?"Stop posting notifications from this app. Your Marinara preferences will be kept.":
            "Disable access in Pastina Shell and reload the page to stop capture. Save any unfinished work first. Android permissions can also be revoked in system settings.";
        AlertDialog.Builder b=new ShellMenu(host).setTitle((active?"Disable ":"Enable ")+titles[id]+"?")
            .setMessage(active?off:detail[id])
            .setPositiveButton(active?"Disable":"Enable",(d,w)->{
                if(active||id==0){set(id,!active);return;}
                if(id==3)manager.createNotificationChannel(new NotificationChannel(channel,"Marinara replies",NotificationManager.IMPORTANCE_DEFAULT));
                if(allowed(id)){set(id,true);return;}
                boolean blocked=(id==3&&(Build.VERSION.SDK_INT<33||host.checkSelfPermission(perms[id])==0))||
                  (prefs.getBoolean("asked"+id,false)&&!host.shouldShowRequestPermissionRationale(perms[id]));
                awaiting=id;
                if(blocked){returning=true;settings(id==3);return;}
                prefs.edit().putBoolean("asked"+id,true).apply();
                host.requestPermissions(new String[]{perms[id]},100+id);
            }).setNegativeButton("Cancel",(d,w)->sync()).setOnCancelListener(d->sync()).setOnDismissListener(d->busy=false);
        b.show();
    }
    void result(int id){
        if(awaiting!=id)return;
        awaiting=-1;set(id,allowed(id));
    }
    void set(int id,boolean value){
        if(id==0){
            if(value){prepareBash();return;}
            try{Engine.toggle(false);Main.worker.execute(()->Engine.publishGuide(host.getApplicationContext()));}catch(Exception e){toastMessage("Server unavailable");}
        }else{
            boolean was=enabled(id);
            prefs.edit().putBoolean("on"+id,value).apply();
            if(id==4&&!value)host.bridge.stopShare();
            if(id==3&&!value){ConversationAlert.clear(host);replies.actions.reset();if(host.bridge!=null)host.bridge.stopCall();manager.cancelAll();}
            if(id==3&&value)toastMessage("Select Mobile App for background replies or generation completions in Marinara settings.");
            if((id==1||id==2)&&was&&!value){
                host.bridge.stopSpeech();host.web.reload();
            }
        }
        sync();
    }
    void toastMessage(String text){android.widget.Toast.makeText(context,text,android.widget.Toast.LENGTH_LONG).show();}
    void sync(){
        if(host.dock!=null)host.dock.refresh();
        if(host.web!=null && host.local(host.web.getUrl()))host.web.evaluateJavascript(
             "window.dispatchEvent(new CustomEvent('marinara:native-notification-permission',{detail:'"+permission()+"'}));window.dispatchEvent(new Event('marinara:android-bridge-ready'))",null);
    }
    void capture(PermissionRequest r){
        if(!host.local(r.getOrigin().toString())||!host.local(host.web.getUrl())){r.deny();return;}
        List<String> yes=new ArrayList<>();
        for(String resource:r.getResources()){
            int id=PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)?1:PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)?2:-1;
            if(id<0||!enabled(id)||(!host.hasWindowFocus()&&(id!=1||host.bridge==null||!host.bridge.backgroundCall()))){
                r.deny();
                if(id>0)toastMessage("Enable "+titles[id]+" in the utility dock first.");
                return;
            }
            yes.add(resource);
        }
        if(yes.isEmpty())r.deny();else r.grant(yes.toArray(new String[0]));
    }
    void notifyUser(String title,String tag){
        if(!enabled(3)||title==null||title.isEmpty())return;
        title=title.substring(0,Math.min(140,title.length()));
        tag=tag==null?"message":tag.substring(0,Math.min(120,tag.length()));
        long now=SystemClock.elapsedRealtime();
        if(last.equals(title+"|"+tag)&&now-lastAt<800)return;
        last=title+"|"+tag;lastAt=now;
        postReply(title,tag,"Open Marinara to read it.",null);
    }
    String otherChannel(){
        String id="pastina.other";
        manager.createNotificationChannel(new NotificationChannel(id,"Other notifications",NotificationManager.IMPORTANCE_LOW));
        return id;
    }
    void postReply(String title,String tag,String body,android.graphics.Bitmap image){
        PendingIntent open=PendingIntent.getActivity(context,0,new Intent(context,Main.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        boolean chat=tag.startsWith(MessageActions.PREFIX);
        if(chat&&replies.chats.muted(tag))return;
        Notification.Builder builder=new Notification.Builder(context,chat?channel:otherChannel()).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
          .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setSmallIcon(android.R.drawable.stat_notify_chat)
          .setContentIntent(open);
        if(chat&&image!=null)ConversationAlert.apply(context,builder,tag,title,body,image);
        replies.actions.attach(builder,tag);
        Notification n=builder.build();
        try{
            manager.notify(tag,1,n);
            if(chat)replies.trace("NotificationManager accepted a chat notification");
        }catch(SecurityException ignored){
            if(chat)replies.trace("Android rejected a chat notification");
        }
    }
}
