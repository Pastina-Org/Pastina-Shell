package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import java.util.*;

final class ConversationAlert {
    static final String OPEN="local.pastina.shell.OPEN_CHAT";
    static String destination(Intent intent){
        if(intent==null||!OPEN.equals(intent.getAction())||intent.getData()==null)return null;
        String chat=intent.getData().getSchemeSpecificPart();
        return chat!=null&&chat.matches("[A-Za-z0-9_-]{1,128}")?chat:null;
    }

    static void apply(Context host,Notification.Builder builder,String tag,String title,String body,Bitmap image){
        String chat=tag.substring(MessageActions.PREFIX.length());
        if(!chat.matches("[A-Za-z0-9_-]{1,128}"))return;
        Intent open=new Intent(host,Main.class).setAction(OPEN).setData(Uri.parse("pastina-chat:"+chat));
        Bitmap portraitBitmap=roundPortrait(image);
        Icon portrait=Icon.createWithBitmap(portraitBitmap);
        Person sender=new Person.Builder().setKey(tag).setName(title).setIcon(portrait).build();
        Person self=new Person.Builder().setName("You").build();
        builder.setCategory(Notification.CATEGORY_MESSAGE)
            .setContentIntent(PendingIntent.getActivity(host,0,open,PendingIntent.FLAG_IMMUTABLE))
            .setStyle(new Notification.MessagingStyle(self).setGroupConversation(false)
                .addMessage(body,System.currentTimeMillis(),sender));
        if(Build.VERSION.SDK_INT<30)return;
        try{
            ShortcutManager shortcuts=host.getSystemService(ShortcutManager.class);
            ShortcutInfo.Builder info=new ShortcutInfo.Builder(host,tag).setShortLabel(title)
                .setIntent(open).setIcon(portrait).setPerson(sender).setLongLived(true);
            ShortcutInfo shortcut=info.build();
            shortcuts.pushDynamicShortcut(shortcut);
            builder.setShortcutId(shortcut.getId());
            host.getSharedPreferences("conversationIds",0).edit().putBoolean(tag,true).apply();
        }catch(RuntimeException e){android.util.Log.w("Pastina","Conversation shortcut unavailable",e);}
    }

    static Bitmap roundPortrait(Bitmap source){
        int size=Math.min(source.getWidth(),source.getHeight());
        Bitmap output=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas=new android.graphics.Canvas(output);
        android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG|android.graphics.Paint.FILTER_BITMAP_FLAG);
        android.graphics.Rect src=new android.graphics.Rect((source.getWidth()-size)/2,(source.getHeight()-size)/2,(source.getWidth()+size)/2,(source.getHeight()+size)/2);
        android.graphics.RectF dst=new android.graphics.RectF(0,0,size,size);
        float radius=size*0.23f;
        canvas.drawRoundRect(dst,radius,radius,paint);
        paint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(source,src,dst,paint);
        paint.setXfermode(null);
        return output;
    }

    static void clear(Main host){
        if(Build.VERSION.SDK_INT<30)return;
        SharedPreferences ids=host.getSharedPreferences("conversationIds",0);
        List<String> keys=new ArrayList<>(ids.getAll().keySet());
        if(keys.isEmpty())return;
        try{
            host.getSystemService(ShortcutManager.class).removeLongLivedShortcuts(keys);
            ids.edit().clear().apply();
        }catch(RuntimeException e){android.util.Log.w("Pastina","Could not clear conversation shortcuts",e);}
    }
}
