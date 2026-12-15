package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

public class MessageActions extends BroadcastReceiver {
    static ReplyAlerts current;
    static final int DEBUG=802;
    static final String PREFIX="marinara-chat-";
    final Map<String,String> targets=new HashMap<>();
    String debugChat,debugName,job,uiTest;
    ReplyAlerts alerts;

    public MessageActions(){}
    MessageActions(ReplyAlerts alerts){this.alerts=alerts;current=alerts;}

    @Override public void onReceive(Context context,Intent intent){
        if(current==null)return;
        Bundle results=RemoteInput.getResultsFromIntent(intent);
        CharSequence text=results==null?null:results.getCharSequence("response");
        current.actions.dispatch(intent,text==null?"":text.toString().trim());
    }

    PendingIntent button(String action,String id,boolean input){
        Context host=alerts.context;
        Intent intent=new Intent(host,MessageActions.class).setAction(action)
            .setData(android.net.Uri.parse("pastina-message:"+id));
        int flags=input?(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0)|PendingIntent.FLAG_ONE_SHOT:PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(host,0,intent,flags);
    }

    void attach(Notification.Builder builder,String tag){
        if(!alerts.detailed()||!tag.startsWith(PREFIX))return;
        String chat=tag.substring(PREFIX.length());
        if(!chat.matches("[A-Za-z0-9_-]{1,128}"))return;
        targets.values().remove(chat);
        String id=UUID.randomUUID().toString();
        targets.put(id,chat);
        builder.addAction(new Notification.Action.Builder(null,"Mute",button("mute",id,false)).build());
        if(alerts.host==null)return;
        ReplyAlerts.Reply event=alerts.latest.get(tag);
        if(event!=null&&event.conversation)
            builder.addAction(new Notification.Action.Builder(null,"Block",button("disable",id,false)).build());
        builder.addAction(new Notification.Action.Builder(null,"Reply",button("reply",id,true))
            .addRemoteInput(new RemoteInput.Builder("response").setLabel("Reply").build())
            .setAllowGeneratedReplies(false).build());
    }

    void reset(){
        targets.clear();
        debugChat=null;
        alerts.access.manager.cancel(DEBUG);
    }

    void toggle(){
        if(debugChat!=null){resetDebug();return;}
        Main host=alerts.host;
        if(!alerts.access.enabled(3)||host.web==null){alerts.access.toastMessage("Enable notifications and open a conversation.");return;}
        host.web.evaluateJavascript("localStorage.getItem('marinara-active-chat-id')",raw->{
            String chat=raw==null?"":raw.replace(String.valueOf((char)34),"");
            if(!chat.matches("[A-Za-z0-9_-]{1,128}")||chat.equals("null")){
                alerts.access.toastMessage("Open a conversation first.");return;
            }
            new AlertDialog.Builder(host).setTitle("Test autonomous messages?")
                .setMessage("Both buttons generate real messages in the current conversation and may use paid API credits. The target stays fixed until you turn the test off. Switch apps before testing.")
                .setPositiveButton("Enable",(d,w)->{debugChat=chat;debugName=UUID.randomUUID().toString();debug("Ready · "+chat);})
                .setNegativeButton("Cancel",null).show();
        });
    }
    void resetDebug(){debugChat=null;alerts.access.manager.cancel(DEBUG);}
    void debug(String status){
        if(debugChat==null||!alerts.access.enabled(3))return;
        Notification.Builder b=new Notification.Builder(alerts.context,alerts.access.otherChannel())
            .setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("Autonomous message test")
            .setContentText(status).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE);
        for(String name:new String[]{"UI","Server","Stop"})
            b.addAction(new Notification.Action.Builder(null,name,button(name,debugName,false)).build());
        alerts.access.manager.notify(DEBUG,b.build());
    }
    void dispatch(Intent intent,String text){
        if(!alerts.access.enabled(3)||intent.getData()==null)return;
        String id=intent.getData().getSchemeSpecificPart(),action=intent.getAction();
        boolean reply="reply".equals(action);
        if("mute".equals(action)||"disable".equals(action)){
            String target=targets.get(id);
            if(target==null||!alerts.detailed())return;
            if("mute".equals(action)){
                ReplyAlerts.Reply event=alerts.latest.get(PREFIX+target);
                alerts.chats.mute(target,event==null?"Chat":event.name,alerts.access.prefs.getInt("duration",1));
                targets.remove(id);
            }else if(alerts.host!=null&&alerts.host.web!=null&&alerts.host.local(alerts.host.web.getUrl()))
                alerts.host.web.evaluateJavascript("window.__pastinaDisable?.("+JSONObject.quote(target)+")",null);
            return;
        }
        String chat=reply?targets.remove(id):debugChat;
        if(chat==null||(!reply&&!id.equals(debugName)))return;
        if("Stop".equals(action)){resetDebug();return;}
        if(reply&&(!alerts.detailed()||text.isEmpty()))return;
        if(job!=null||alerts.host==null||alerts.host.web==null||!alerts.host.local(alerts.host.web.getUrl())){
            if(reply)alerts.access.notifyUser("Reply not sent. Open Marinara.",PREFIX+chat);
            else debug("Busy. Try again later.");
            return;
        }
        if("UI".equals(action))uiTest=PREFIX+chat;
        job=UUID.randomUUID().toString();
        String request=job;
        if(reply)alerts.access.manager.cancel(PREFIX+chat,1);
        else debug(action+" · Generating…");
        alerts.handler.postDelayed(()->finish(request,reply,chat,"Timed out. Check chat before retrying."),180000);
        if("Server".equals(action)){
            try{
                File home=alerts.host.getFilesDir();
                File temp=new File(home,"debug-request.tmp");
                try(FileOutputStream out=new FileOutputStream(temp)){out.write((request+" "+chat).getBytes("UTF-8"));}
                if(!temp.renameTo(new File(home,"debug-request")))throw new IOException();
            }catch(IOException e){finish(request,false,chat,"Cannot reach scheduler");}
            return;
        }
        alerts.host.web.evaluateJavascript("window.__pastinaGenerate?.("+JSONObject.quote(request)+","+JSONObject.quote(chat)+","+JSONObject.quote(text)+")",null);
    }
    void finish(String id,boolean reply,String chat,String error){
        if(!id.equals(job))return;
        uiTest=null;
        job=null;
        if(reply){
            if(!error.isEmpty())alerts.access.notifyUser(error,PREFIX+chat);
        }else debug(error.isEmpty()?"Message generated":error);
    }
}
