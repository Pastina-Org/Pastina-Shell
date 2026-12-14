package local.marinara.standalone;

import android.app.*;
import android.content.*;

import android.os.*;
import android.provider.Settings;
import java.util.*;

final class ChatOptions {
    final Access access;
    final SharedPreferences prefs;
    final Main host;
    final String[] times={"1 hour","8 hours","24 hours","Forever"};
    final int[] hours={1,8,24,0};

    ChatOptions(Access access){
        this.access=access;
        host=access.host;
        prefs=access.prefs;
    }

    void popup(){
        access.manager.createNotificationChannel(new NotificationChannel(Access.channel,"Marinara replies",NotificationManager.IMPORTANCE_DEFAULT));
        host.startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE,host.getPackageName())
            .putExtra(Settings.EXTRA_CHANNEL_ID,Access.channel));
    }

    boolean muted(String tag){
        return tag!=null&&prefs.getLong("mute."+tag,0)>System.currentTimeMillis();
    }

    void mute(String chat,String label,int index){
        String tag=MessageActions.PREFIX+chat;
        long until=index==3?Long.MAX_VALUE:System.currentTimeMillis()+hours[index]*3600000L;
        prefs.edit().putLong("mute."+tag,until).putString("label."+tag,label).apply();
        access.manager.cancel(tag,1);
        access.toastMessage("Chat muted · "+times[index]);
    }

    void duration(String chat,String label){
        new ShellMenu(host).setTitle(chat==null?"Mute duration from notifications":"Mute this chat")
            .setSingleChoiceItems(times,prefs.getInt("duration",1),(dialog,i)->{
                if(chat==null)prefs.edit().putInt("duration",i).apply();
                else mute(chat,label,i);
                dialog.dismiss();
            }).setNegativeButton("Cancel",null).show();
    }

    void active(){
        host.web.evaluateJavascript("JSON.stringify(window.__pastinaChat?.())",raw->{
            try{
                org.json.JSONArray row=new org.json.JSONArray(new org.json.JSONTokener(raw).nextValue().toString());
                String id=row.getString(0);
                if(!id.matches("[A-Za-z0-9_-]{1,128}")||row.isNull(0))throw new IllegalArgumentException();
                duration(id,row.optString(1,id));
            }catch(Exception e){access.toastMessage("Open a chat first.");}
        });
    }

    void manage(){
        List<String> tags=new ArrayList<>(),labels=new ArrayList<>();
        for(String key:prefs.getAll().keySet()){
            if(!key.startsWith("mute."))continue;
            String tag=key.substring(5);
            if(!muted(tag)){clear(tag);continue;}
            long end=prefs.getLong(key,0);
            tags.add(tag);
            String name=prefs.getString("label."+tag,"Chat");
            labels.add(name+" · "+tag.substring(Math.max(0,tag.length()-6))+"\n"+
                (end==Long.MAX_VALUE?"Forever":java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(end))));
        }
        if(tags.isEmpty()){access.toastMessage("No muted chats");return;}
        new ShellMenu(host).setTitle("Tap a chat to unmute")
            .setItems(labels.toArray(new String[0]),(d,i)->{clear(tags.get(i));access.toastMessage("Chat unmuted");})
            .setNegativeButton("Close",null).show();
    }
    void clear(String tag){prefs.edit().remove("mute."+tag).remove("label."+tag).apply();}

}
