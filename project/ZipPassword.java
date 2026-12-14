package local.marinara.standalone;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

final class ZipPassword {
    static final int PICK_TEXT=74;
    private final Main host;
    private EditText pendingField;
    ZipPassword(Main host){this.host=host;}

    void show(String title,String message,Consumer<char[]> unlock,Runnable cancel){
        EditText field=new EditText(host);
        field.setInputType(129);
        field.setSaveEnabled(false);
        field.setSingleLine();
        field.setHint("ZIP password");
        AlertDialog dialog=new AlertDialog.Builder(host)
            .setTitle(title).setMessage(message).setView(field)
            .setNeutralButton("Use password file",null)
            .setNegativeButton("Cancel",(d,w)->cancel.run())
            .setOnCancelListener(d->cancel.run())
            .setPositiveButton("Unlock",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            pendingField=field;
            Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain");
            try{host.startActivityForResult(intent,PICK_TEXT);}
            catch(android.content.ActivityNotFoundException e){pendingField=null;field.setError("File picker unavailable.");}
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String password=field.getText().toString().trim();
            if(password.isEmpty()){field.setError("Enter the ZIP password.");return;}
            field.setText("");
            dialog.dismiss();
            unlock.accept(password.toCharArray());
        });
        dialog.setOnDismissListener(d->{if(pendingField==field)pendingField=null;});
    }

    void picked(Uri uri){
        EditText field=pendingField;
        pendingField=null;
        if(field==null||uri==null)return;
        Main.worker.execute(()->{
            String candidate=null;
            try(InputStream in=host.getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException();
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] buf=new byte[256];
                for(int n;(n=in.read(buf))!=-1;){
                    out.write(buf,0,n);
                    if(out.size()>4096)throw new IOException();
                }
                String value=new String(out.toByteArray(),StandardCharsets.UTF_8).replaceFirst("^\uFEFF","").trim();
                if(value.isEmpty()||value.indexOf('\n')>=0||value.indexOf('\r')>=0)throw new IOException();
                candidate=value;
            }catch(IOException|SecurityException ignored){}
            String result=candidate;
            host.runOnUiThread(()->{
                if(!field.isAttachedToWindow()||host.isDestroyed())return;
                if(result==null)field.setError("Choose a text file with the password on one line.");
                else{field.setError(null);field.setText(result);field.setSelection(field.length());}
            });
        });
    }
}
