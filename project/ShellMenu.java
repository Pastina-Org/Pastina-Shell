package local.marinara.standalone;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

final class ShellMenu extends AlertDialog.Builder {
    static boolean unlocked;
    static int color(Context c){return c.getSharedPreferences("dock",0).getInt("color",0xff181922);}
    static int ink(int color){return Color.luminance(color)>.18?0xff101014:Color.WHITE;}
    ShellMenu(Context c){super(c,ink(color(c))==Color.WHITE?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    @Override public AlertDialog create(){
        AlertDialog dialog=super.create();
        GradientDrawable panel=new GradientDrawable();
        panel.setCornerRadius(18*getContext().getResources().getDisplayMetrics().density);
        panel.setColor(color(getContext()));
        dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(panel,(int)(16*getContext().getResources().getDisplayMetrics().density)));
        return dialog;
    }
    static void unlock(Main host){
        EditText entry=new EditText(host);entry.setInputType(129);entry.setSaveEnabled(false);
        new ShellMenu(host).setTitle("Pastina developer access").setView(entry)
            .setPositiveButton("Unlock",(d,w)->{
                try{
                    byte[] digest=MessageDigest.getInstance("SHA-256").digest(entry.getText().toString().getBytes(StandardCharsets.UTF_8));
                    String actual=android.util.Base64.encodeToString(digest,android.util.Base64.NO_WRAP);
                    if(actual.equals("QZqhO09ZM2t/j0tbod6jRS21vE4r+MJnVlHsxBUm5lo=")){
                        unlocked=true;new Developer(host).show();
                    }else host.access.toastMessage("Incorrect developer secret");
                }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
            }).setNegativeButton("Cancel",null).show();
    }
    static void report(Main host){
        try{
            android.content.pm.PackageInfo app=host.getPackageManager().getPackageInfo(host.getPackageName(),0);
            android.content.pm.PackageInfo web=android.webkit.WebView.getCurrentWebViewPackage();
            String engine="Unavailable";
            try{engine=new org.json.JSONObject(Engine.read(new java.io.File(host.getFilesDir(),"engine/package.json"))).getString("version");}
            catch(Exception ignored){}
            android.app.ActivityManager.MemoryInfo memory=new android.app.ActivityManager.MemoryInfo();
            host.getSystemService(ActivityManager.class).getMemoryInfo(memory);
            String report="Pastina Shell "+app.versionName+" ("+app.getLongVersionCode()+")\nMarinara "+engine+
                "\nDevice: "+android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+
                "\nAndroid "+android.os.Build.VERSION.RELEASE+" (API "+android.os.Build.VERSION.SDK_INT+")"+
                "\nABI: "+android.os.Build.SUPPORTED_ABIS[0]+"\nRAM: "+memory.totalMem/1048576+" MiB"+
                "\nWebView: "+(web==null?"Unavailable":web.packageName+" "+web.versionName)+
                "\nServer running: "+(Engine.child!=null&&Engine.child.isAlive())+
                "\nAutomatic updates: "+!host.getSharedPreferences("app",0).getBoolean("skip",false);
            host.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Pastina device information",report));
            host.access.toastMessage("Device information copied");
        }catch(Exception e){host.access.toastMessage("Could not copy device information");}
    }
}
