package local.marinara.standalone;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import android.view.*;
import java.io.*;
import java.util.UUID;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.*;

final class Vault {
    final Main host;
    String password;
    File selected;
    Vault(Main h){host=h;}
    void offer(File file){
        selected=file;stamp=System.currentTimeMillis();
        password=UUID.randomUUID().toString();
        LinearLayout box=new LinearLayout(host);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(42,24,42,16);
        TextView info=new TextView(host);
        info.setText("Pastina will encrypt your ZIP. Save the password separately before exporting. Pastina cannot show it again after you leave this screen.\n\n"+(file==null?(host.web==null?"Restore this ZIP through Pastina.":"Save drafts first. Export stops Marinara, saves the project and data, then restarts without updating. Restore through Pastina."):"Select this ZIP directly in Marinara’s backup importer. Pastina will ask for the password."));
        box.addView(info);
        EditText field=new EditText(host);field.setText(password);field.setKeyListener(null);field.setSaveEnabled(false);
        field.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());box.addView(field);
        CheckBox reveal=new CheckBox(host);reveal.setText("Reveal password");box.addView(reveal);
        reveal.setOnCheckedChangeListener((v,on)->field.setTransformationMethod(on?null:android.text.method.PasswordTransformationMethod.getInstance()));
        host.action(box,"Copy password",()->{
            ClipData clip=ClipData.newPlainText("ZIP password",password);
            android.os.PersistableBundle extras=new android.os.PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);
            host.getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        });
        host.action(box,"Save password as .txt",()->pick(71,"text/plain",name()+".txt"));
        ScrollView scroll=new ScrollView(host);scroll.addView(box);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("Save your ZIP password").setView(scroll)
            .setPositiveButton("Export ZIP",(d,w)->pick(72,"application/zip",name()+".zip"))
            .setNegativeButton("Cancel",(d,w)->clear()).setOnCancelListener(d->clear()).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
    }
    String name(){return (selected==null?"Pastina-recovery-":"Marinara-backup-")+stamp;}
    long stamp=System.currentTimeMillis();
    void clear(){password=null;selected=null;}
    void pick(int id,String type,String name){
        host.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE,name),id);
    }
    void save(int id,Uri uri){
        String pass=password;File backup=selected;
        if(id==72)clear();
        if(uri==null)return;
        if(pass==null){host.access.toastMessage("Password expired. Start the export again.");return;}
        boolean resume=id==72&&backup==null&&host.web!=null;
        if(resume)host.closeForRestart();
        if(id==72&&backup==null)host.status("Encrypting recovery ZIP…");
        Main.worker.execute(()->{
            boolean full=id==72&&backup==null;
            String message;
            try{
                if(full)Engine.stop();
                try(OutputStream raw=host.getContentResolver().openOutputStream(uri,"wt")){
                    if(raw==null)throw new IOException("Destination unavailable");
                    if(id==71){raw.write((pass+"\n").getBytes("UTF-8"));message="Password saved.";}
                    else{
                        ZipParameters p=new ZipParameters();
                        p.setFileNameInZip(full?"Pastina-recovery.zip":"Marinara-backup.zip");
                        p.setEncryptFiles(true);p.setEncryptionMethod(EncryptionMethod.AES);p.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);
                        p.setCompressionLevel(CompressionLevel.FASTEST);
                        try(net.lingala.zip4j.io.outputstream.ZipOutputStream zip=new net.lingala.zip4j.io.outputstream.ZipOutputStream(new BufferedOutputStream(raw,262144),pass.toCharArray())){
                            zip.putNextEntry(p);
                            int errors=0;
                            if(full)errors=new Recovery(host.getFilesDir(),new FilterOutputStream(zip){
                                public void write(byte[] bytes,int off,int len)throws IOException{out.write(bytes,off,len);}
                                public void close()throws IOException{flush();}
                            }).write();
                            else{
                                if(!java.util.Arrays.asList(BashBackup.list(host.backupFolder())).contains(backup))throw new IOException("Backup expired");
                                BashBackup.export(backup,zip);
                            }
                            zip.closeEntry();
                            message=errors==0?"Encrypted ZIP saved.":"Incomplete ZIP. Unreadable entries: "+errors;
                        }
                    }
                }
            }catch(Exception e){message="Export failed. Discard the incomplete file. "+e.getMessage();}
            String result=message;
            host.runOnUiThread(()->{if(resume){
                host.retry(true);
                new AlertDialog.Builder(host).setTitle("Full Marinara export").setMessage(result).setPositiveButton("OK",null).show();
            }else if(full)host.recoveryPanel(result);else host.access.toastMessage(result);});
        });
    }
}
