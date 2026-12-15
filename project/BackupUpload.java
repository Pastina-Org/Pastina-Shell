package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.webkit.ValueCallback;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class BackupUpload extends ContentProvider {
    private static final String NAME="Marinara-backup.zip";
    private static final Map<Uri,File> active=new ConcurrentHashMap<>();
    private static File folder(Context c){return new File(c.getCacheDir(),"backup-uploads");}
    public boolean onCreate(){
        File[] stale=folder(getContext()).listFiles();
        if(stale!=null)for(File f:stale)f.delete();
        return true;
    }
    public String getType(Uri uri){
        File file=active.get(uri);
        return file!=null&&file.getName().toLowerCase(Locale.ROOT).endsWith(".apk")?"application/vnd.android.package-archive":"application/zip";
    }
    public Cursor query(Uri uri,String[] fields,String where,String[] args,String order){
        String[] keys=fields==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:fields;
        MatrixCursor rows=new MatrixCursor(keys);
        File file=active.get(uri);
        if(file!=null){
            MatrixCursor.RowBuilder row=rows.newRow();
            for(String key:keys)row.add(OpenableColumns.DISPLAY_NAME.equals(key)?(file.getName().toLowerCase(Locale.ROOT).endsWith(".apk")?file.getName():NAME):OpenableColumns.SIZE.equals(key)?Long.valueOf(file.length()):null);
        }
        return rows;
    }
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        File file=active.get(uri);
        if(file==null||!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    static Uri publishApk(Main host,File file){
        Uri uri=Uri.parse("content://"+host.getPackageName()+".backup/"+UUID.randomUUID()+"/"+file.getName());
        active.put(uri,file);
        new Handler(Looper.getMainLooper()).postDelayed(()->discard(uri),1200000L);
        return uri;
    }
    static void discard(Uri uri){
        File f=active.remove(uri);if(f!=null)f.delete();
    }
    static void clear(){for(Uri uri:active.keySet())discard(uri);}
    static String wrapper(Main h,Uri uri)throws IOException{
        try(DataInputStream in=new DataInputStream(h.getContentResolver().openInputStream(uri))){
            if(in.readInt()!=0x504b0304)return "";
            byte[] header=new byte[26];in.readFully(header);
            if((header[2]&1)==0||(header[4]&255)!=99)return "";
            int size=(header[22]&255)+256*(header[23]&255);
            if(size>64)return "";
            byte[] bytes=new byte[size];in.readFully(bytes);
            return new String(bytes,"UTF-8");
        }catch(EOFException e){return "";}
    }
    static void handle(Main h,Uri[] files){
        ValueCallback<Uri[]> cb=h.chooser;
        if(files==null||files.length==0){h.chooser=null;cb.onReceiveValue(null);return;}
        Main.worker.execute(()->{
            try{
                String found="";
                for(Uri u:files){
                    String name=wrapper(h,u);
                    if(NAME.equals(name)||"Pastina-recovery.zip".equals(name)){found=name;break;}
                }
                String type=found;
                h.runOnUiThread(()->{
                    if(h.chooser!=cb||h.isDestroyed())return;
                    if(type.isEmpty())finish(h,cb,files);
                    else if(!NAME.equals(type)||files.length!=1){
                        finish(h,cb,null);
                        new AlertDialog.Builder(h).setTitle("Pastina backup").setMessage(NAME.equals(type)?"Select only the encrypted backup.":"This is a full recovery ZIP. Use Restore from ZIP on Pastina’s recovery screen.").setPositiveButton("OK",null).show();
                    }else ask(h,cb,files[0],false);
                });
            }catch(Exception e){h.runOnUiThread(()->{finish(h,cb,null);h.access.toastMessage("Unable to read the selected file.");});}
        });
    }
    static void finish(Main h,ValueCallback<Uri[]> cb,Uri[] files){
        if(h.chooser!=cb)return;
        h.chooser=null;
        cb.onReceiveValue(h.web!=null&&h.local(h.web.getUrl())?files:null);
    }
    static void ask(Main h,ValueCallback<Uri[]> cb,Uri uri,boolean retry){
        h.zipPassword.show("Unlock Marinara backup",
            retry?"Check your password and make sure the ZIP is complete.":"Enter the password to unlock this Pastina backup and pass it to Marinara.",pass->{
                AlertDialog wait=new AlertDialog.Builder(h).setMessage("Unlocking and checking backup…").setCancelable(false).show();
                Main.worker.execute(()->{
                    File tmp=null;
                    try{
                        File dir=folder(h);dir.mkdirs();
                        tmp=File.createTempFile("upload-",".zip",dir);
                        try(InputStream raw=h.getContentResolver().openInputStream(uri);
                            net.lingala.zip4j.io.inputstream.ZipInputStream zip=new net.lingala.zip4j.io.inputstream.ZipInputStream(new BufferedInputStream(raw,131072),pass)){
                            net.lingala.zip4j.model.LocalFileHeader entry=zip.getNextEntry();
                            if(entry==null||!entry.isEncrypted()||!NAME.equals(entry.getFileName()))throw new IOException();
                            h.repo.copy(zip,tmp,-1,-1);
                        }
                        BashBackup.verify(tmp,null);
                        File ready=tmp;
                        h.runOnUiThread(()->{
                            if(h.isDestroyed()||h.chooser!=cb){ready.delete();return;}
                            wait.dismiss();
                            Uri local=Uri.parse("content://"+h.getPackageName()+".backup/"+UUID.randomUUID()+"/"+NAME);
                            active.put(local,ready);
                            new Handler(Looper.getMainLooper()).postDelayed(()->discard(local),1200000L);
                            finish(h,cb,new Uri[]{local});
                        });
                    }catch(Exception e){
                        if(tmp!=null)tmp.delete();
                        h.runOnUiThread(()->{
                            if(h.isDestroyed()||h.chooser!=cb)return;
                            wait.dismiss();
                            if(e.getMessage()!=null&&e.getMessage().contains("storage")){finish(h,cb,null);h.access.toastMessage("Insufficient storage to unlock backup.");}
                            else ask(h,cb,uri,true);
                        });
                    }finally{Arrays.fill(pass,(char)0);}
                });
            },()->finish(h,cb,null));
    }
}
