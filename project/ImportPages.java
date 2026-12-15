package local.marinara.standalone;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class ImportPages {
    final Main host;
    final RepoImport repo;
    final String[] commands={
        "termux-setup-storage",
        "pkg install -y zip",
        "cd \"$HOME\" && test -f Marinara-Engine/packages/server/src/index.ts && zip -r -y -q -MM \"$HOME/marinara-repo-$$.zip\" Marinara-Engine -x '*/node_modules/*' '*/.pnpm/*' '*/.git/*' '*/dist/*'",
        "mkdir -p \"$HOME/storage/downloads/marinara-repo\"",
        "cp \"$HOME/marinara-repo-$$.zip\" \"$HOME/storage/downloads/marinara-repo/marinara-repo.zip\""
    };
    ImportPages(Main host,RepoImport repo){this.host=host;this.repo=repo;}

    void choose(){
        new AlertDialog.Builder(host).setTitle("Do you need a full ZIP?")
            .setMessage("Most people can start fresh and restore a backup inside Marinara. Choose a full folder ZIP to keep source edits or move a large installation when Marinara’s restore times out.\n\nOnly import a project you trust. Its code will run in Pastina.")
            .setPositiveButton("Continue with ZIP",(d,w)->sources())
            .setNegativeButton("Go back",null).show();
    }
    void sources(){
        LinearLayout box=host.panel("Import Marinara","Where did you create your ZIP?");
        host.action(box,"Pastina Native Backup",this::picker);
        host.action(box,"Termux ZIP",this::termux);
        host.action(box,"PC ZIP",this::pc);
        host.action(box,"Back",()->{if(host.recovering)host.recoveryPanel(host.failure);else repo.first();});
    }
    void picker(){
        host.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),73);
    }
    void paragraph(LinearLayout box,String text,boolean code){
        TextView view=new TextView(host);
        int pad=host.panelDp(12);
        view.setPadding(pad,pad,pad,pad);
        view.setText(text);view.setTextSize(code?13:16);
        view.setTextColor(code?0xffffede7:0xff59313b);
        view.setLineSpacing(host.panelDp(3),1);
        if(code){
            view.setTextIsSelectable(true);
            view.setTypeface(Typeface.MONOSPACE);
            view.setBackgroundColor(0xff412d35);
        }
        box.addView(view,new LinearLayout.LayoutParams(-1,-2));
        if(code)host.action(box,"Copy command",()->{
            host.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Termux command",text));
            host.access.toastMessage("Command copied");
        });
    }
    void pc(){
        LinearLayout box=host.panel("PC ZIP","");
        host.action(box,"Import ZIP",this::picker);
        paragraph(box,"Stop Marinara on your computer. In your file explorer, find the folder containing Marinara Engine. Compress the entire Marinara folder into a ZIP, including your data.",false);
        paragraph(box,"Transfer the ZIP to your phone. A direct USB connection is best. If you use cloud storage, use a private, secure account with a provider you trust. Select the ZIP above.",false);
        host.action(box,"Back",this::sources);
    }
    void termux(){
        LinearLayout box=host.panel("Termux ZIP","");
        host.action(box,"Import ZIP",this::picker);
        host.action(box,"Download Bash script",()->host.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"pastina-export.txt"),75));
        paragraph(box,"Stop Marinara first. These steps assume your project is in ~/Marinara-Engine and uses its default data folder. The ZIP includes private data. Keep it somewhere safe.",false);
        paragraph(box,"1. In Termux, allow access to Downloads. Accept the Android prompt.",false);
        paragraph(box,commands[0],true);
        paragraph(box,"2. If you downloaded the script, save it in Downloads as pastina-export.txt. Run it directly with Bash. No renaming is needed. The script handles the remaining steps. Otherwise continue manually in this same Termux session.",false);
        paragraph(box,"bash \"$HOME/storage/downloads/pastina-export.txt\"",true);
        String[] labels={"Install the ZIP tool.","Create the archive. Pastina supplies fresh dependencies and compiled files.","Create the destination in Downloads.","Copy the ZIP into that folder. This replaces any previous marinara-repo.zip."};
        for(int i=1;i<commands.length;i++){
            paragraph(box,(i+2)+". "+labels[i-1],false);
            paragraph(box,commands[i],true);
        }
        paragraph(box,"After the copy finishes, choose Import ZIP above and open Downloads → marinara-repo → marinara-repo.zip.",false);
        host.action(box,"Back",this::sources);
    }
    void save(Uri uri){
        String script="#!/data/data/com.termux/files/usr/bin/bash\nset -eu\n"+
            "if [ ! -d \"$HOME/storage/downloads\" ]; then termux-setup-storage; read -r -p 'Allow storage access, then press Enter.'; fi\n"+
            "test -d \"$HOME/storage/downloads\"\n"+
            "test -f \"$HOME/Marinara-Engine/packages/server/src/index.ts\" || { echo 'Marinara-Engine folder missing'; exit 1; }\n"+
            commands[1]+"\n"+commands[2]+"\n"+commands[3]+"\n"+
            "if [ -e \"$HOME/storage/downloads/marinara-repo/marinara-repo.zip\" ]; then read -r -p 'Replace existing ZIP? [y/N] ' reply; [[ $reply == [yY] ]] || exit 1; fi\n"+
            commands[4]+"\nrm -- \"$HOME/marinara-repo-$$.zip\"\necho 'Saved Downloads/marinara-repo/marinara-repo.zip'\n";
        Main.worker.execute(()->{
            try(OutputStream out=host.getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new IOException();
                out.write(script.getBytes(StandardCharsets.UTF_8));
            }catch(IOException|SecurityException e){host.runOnUiThread(()->host.access.toastMessage("Could not save script"));return;}
            host.runOnUiThread(()->host.access.toastMessage("Script saved"));
        });
    }
}
