package local.marinara.standalone;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;
import org.json.JSONObject;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.FileHeader;

final class RepoImport {
    final Main h;
    final File home,work,stage,archive,pending;
    final byte[] buf=new byte[131072];
    RepoImport(Main host){
        h=host;home=h.getFilesDir();work=new File(h.getNoBackupFilesDir(),"import");
        stage=new File(work,"engine");archive=new File(work,"input.zip");pending=new File(work,"pending");
    }
    void first(){
        LinearLayout box=h.panel("Welcome to Pastina Shell","Start fresh to set up Marinara or restore a regular backup inside it. Choose the ZIP option if you exported the whole Marinara folder, including your source files and data.");
        h.action(box,"Start with a fresh Marinara Engine",h::start);
        h.action(box,"Import a full Marinara ZIP",this::pick);
    }
    void pick(){new ImportPages(h,this).choose();}
    void fail(Exception e){
        try{rollback();Engine.remove(work);}catch(Exception ex){e.addSuppressed(ex);}
        h.runOnUiThread(()->{h.recovering=true;h.failure="Import stopped. "+e.getMessage();h.recoveryPanel(h.failure);});
    }
    void copy(InputStream in,File to,long expected,long check)throws Exception{
        if(expected>home.getUsableSpace()-134217728L)throw new IOException("Insufficient space for "+to.getName());
        CRC32 crc=new CRC32();long size=0;
        try(OutputStream out=new BufferedOutputStream(new FileOutputStream(to))){
            int n;
            while((n=in.read(buf))!=-1){
                size+=n;
                if(expected>=0&&size>expected)throw new IOException("Incorrect file size");
                if((size>>24)!=((size-n)>>24)&&home.getUsableSpace()<134217728L)throw new IOException("Low storage");
                if(check>=0)crc.update(buf,0,n);
                out.write(buf,0,n);
            }
        }
        if(expected>=0&&size!=expected||check>=0&&crc.getValue()!=check)throw new IOException("Incomplete or corrupt ZIP entry");
    }
    void read(Uri uri){
        h.status("Reading archive…");
        Main.worker.execute(()->{
            try{
                sourceZip=null;cleanImport=false;Engine.stop();rollback();Engine.remove(work);Files.createDirectories(work.toPath());
                try(InputStream in=h.getContentResolver().openInputStream(uri)){copy(in,archive,-1,-1);}
                try(ZipFile zip=new ZipFile(archive)){
                    if(zip.isEncrypted()){h.runOnUiThread(this::password);return;}
                }
                inspect(archive);
            }catch(Exception e){fail(e);}
        });
    }
    void password(){password(false);}
    void password(boolean retry){
        h.zipPassword.show("Unlock recovery ZIP",retry?"That password didn’t unlock the ZIP. Check it and try again.":"Enter the password saved when you exported this ZIP.",pass->{
            h.status("Unlocking recovery ZIP…");
            Main.worker.execute(()->{
                File inner=new File(work,"inner.zip");
                try{
                    try(ZipFile zip=new ZipFile(archive,pass)){
                        FileHeader entry=zip.getFileHeader("Pastina-recovery.zip");
                        if(entry==null)throw new IOException("For a pre-Bash backup, select the encrypted ZIP in Marinara’s backup importer.");
                        try(InputStream in=zip.getInputStream(entry)){copy(in,inner,entry.getUncompressedSize(),-1);}
                    }
                    Files.delete(archive.toPath());inspect(inner);
                }catch(net.lingala.zip4j.exception.ZipException e){
                    if(e.getType()==net.lingala.zip4j.exception.ZipException.Type.WRONG_PASSWORD){
                        inner.delete();h.runOnUiThread(()->password(true));
                    }else fail(e);
                }catch(Exception e){fail(e);}
                finally{Arrays.fill(pass,(char)0);}
            });
        },()->Main.worker.execute(()->fail(new IOException("Cancelled."))));
    }
    String version(ZipFile z,String path)throws Exception{
        FileHeader f=z.getFileHeader(path);
        if(f==null||f.getUncompressedSize()>1048576)throw new IOException("Invalid project manifest");
        try(InputStream in=z.getInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            int n;while((n=in.read(buf))!=-1){if(out.size()+n>1048576)throw new IOException("Manifest too large");out.write(buf,0,n);}
            return new JSONObject(out.toString("UTF-8")).getString("version");
        }
    }
    void inspect(File file)throws Exception{
        try(ZipFile z=new ZipFile(file)){
            String root=null;
            if(z.getFileHeader("files/engine/package.json")!=null&&z.getFileHeader("recovery.txt")!=null){
                FileHeader report=z.getFileHeader("recovery.txt");
                try(BufferedReader in=new BufferedReader(new InputStreamReader(z.getInputStream(report),"UTF-8"))){
                    in.readLine();
                    if(!"Unreadable entries: 0".equals(in.readLine()))throw new IOException("Incomplete recovery export. Use a complete archive.");
                }
            }
            String suffix="packages/server/src/index.ts";
            if(z.getFileHeaders().size()>300000)throw new IOException("Too many files");
            for(FileHeader f:z.getFileHeaders()){
                String n=f.getFileName();
                if(n.endsWith(suffix)&&!n.contains("node_modules/")&&!n.contains(".pnpm/")){
                    String r=n.substring(0,n.length()-suffix.length());
                    if(r.startsWith("files/")&&!r.equals("files/engine/"))continue;
                    if(root!=null)throw new IOException("Choose one project folder");
                    root=r;
                }
            }
            if(root==null)throw new IOException("Full project missing. Import standard backups inside Marinara.");
            if(z.getFileHeader(root+"packages/client/src/main.tsx")==null||z.getFileHeader(root+"packages/shared/src/index.ts")==null)
                throw new IOException("Incomplete project source");
            String v=version(z,root+"package.json");
            for(String name:new String[]{"client","server","shared"})if(!v.equals(version(z,root+"packages/"+name+"/package.json")))throw new IOException("Mixed engine versions");
            if(!v.matches("[0-9]+[.][0-9]+[.][0-9]+"))throw new IOException("Unexpected release version");
            Set<String> paths=new HashSet<>();
            for(String prefix:new String[]{root+"packages/server/data/",root+"data/","files/data/"})
                for(FileHeader f:z.getFileHeaders())if(!f.isDirectory()&&f.getFileName().startsWith(prefix)){paths.add(prefix);break;}
            if(paths.size()>1)throw new IOException("Multiple data folders. Keep only the active one.");
            String data=paths.isEmpty()?null:paths.iterator().next();
            String base=root;
            h.runOnUiThread(()->h.status("Preparing Android dependencies…"));
            Engine.install(h,stage);
            String bundled=new JSONObject(Engine.read(new File(stage,"package.json"))).getString("version");
            boolean same=v.equals(bundled);
            if(!same){
                String[] a=v.split("[.]"),b=bundled.split("[.]");
                for(int i=0;i<3;i++){int diff=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));if(diff>0)throw new IOException("Archive needs Marinara "+v+". This APK bundles "+bundled+".");if(diff<0)break;}
                if(data==null)throw new IOException("Source requires Marinara "+v+". This APK bundles "+bundled+".");
            }
            String message=(same?"Rebuild Marinara "+v+" from the archived client, server and shared source.":"Older release "+v+". Import data only into "+bundled+"? Source edits will stay in your archive.")+
                (data==null?" No data folder found. Existing data will be kept.":" Replace current Marinara data with "+data+".")+" Pastina will skip updates for this launch to protect your edits.";
            h.runOnUiThread(()->new AlertDialog.Builder(h).setTitle("Confirm import").setMessage(message).setCancelable(false)
                .setNegativeButton("Cancel",(d,w)->Main.worker.execute(()->fail(new IOException("Cancelled."))))
                .setPositiveButton(same?"Restore":"Import data only",(d,w)->{
                    h.status("Restoring files…");
                    Main.worker.execute(()->{try{extract(file,base,data,same);}catch(Exception e){fail(e);}});
                }).show());
        }
    }
    File sourceZip;
    String sourceRoot,sourceData;
    boolean cleanImport;
    void offerRepair(String reason){
        h.runOnUiThread(()->{
            if(h.isFinishing()||h.isDestroyed())return;
            h.starting=false;
            h.recovering=true;
            h.failure=reason;
            LinearLayout box=h.panel("Marinara source could not start",reason+"\n\nA custom edit may refer to a file missing from the ZIP. You can fix the project and choose another ZIP. Your original ZIP is unchanged.");
            h.action(box,"Retry with another ZIP",()->new ImportPages(h,this).picker());
            if(sourceData!=null)h.action(box,"Build from clean source",()->new AlertDialog.Builder(h)
                .setTitle("Use the bundled Marinara source?")
                .setMessage("Replace the current engine with a clean rebuild and restore the data from your ZIP. Any custom source edits will stay in the ZIP. Features that depend on them may be unavailable.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Build and restore",(d,w)->{
                    h.status("Preparing clean Marinara source…");
                    Main.worker.execute(()->{
                        try{
                            Engine.remove(stage);
                            Engine.remove(new File(work,"data"));
                            Engine.install(h,stage);
                            cleanImport=true;
                            extract(sourceZip,sourceRoot,sourceData,false);
                        }catch(Exception e){fail(e);}
                    });
                }).show());
            h.action(box,"Cancel import",()->Main.worker.execute(()->fail(new IOException("Cancelled."))));
        });
    }
    void extract(File file,String root,String data,boolean source)throws Exception{
        File storage=new File(work,"data");
        String[] parts={"packages/client/src/","packages/shared/src/","packages/server/src/"};
        if(source)for(String p:parts)Engine.remove(new File(stage,p));
        try(ZipFile z=new ZipFile(file)){
            for(FileHeader f:z.getFileHeaders()){
                if(f.isDirectory())continue;
                String name=f.getFileName(),rel=null;File base=stage;
                if(data!=null&&name.startsWith(data)){
                    base=storage;rel=name.substring(data.length());
                    if(rel.startsWith("sidecar-runtime/")||rel.endsWith(".writer-lease"))continue;
                }else if(source&&name.startsWith(root)){
                    String path=name.substring(root.length());
                    for(String p:parts)if(path.startsWith(p))rel=path;
                }
                if(rel==null)continue;
                if(rel.contains("\\")||rel.startsWith("/")||rel.contains(":"))throw new IOException("Invalid archive path");
                boolean ignore=false;
                for(String seg:rel.split("/",-1)){
                    if(seg.isEmpty()||seg.equals(".")||seg.equals(".."))throw new IOException("Invalid path");
                    if(seg.equals("node_modules")||seg.equals(".pnpm")||seg.equals(".git"))ignore=true;
                }
                if(ignore)continue;
                byte[] attr=f.getExternalFileAttributes();
                if(attr!=null&&attr.length>=4&&(attr[3]&240)==160)throw new IOException("Unsupported link in source or data");
                File dest=Guide.checked(base.toPath(),rel).toFile();
                Files.createDirectories(dest.getParentFile().toPath());
                if(!dest.createNewFile())throw new IOException("Duplicate entry "+rel);
                try(InputStream in=z.getInputStream(f)){copy(in,dest,f.getUncompressedSize(),f.getCrc());}
            }
        }
        if(data!=null&&(!storage.isDirectory()||(!new File(storage,"storage").isDirectory()&&!new File(storage,"marinara.db").exists())))throw new IOException("No recognized storage folder or marinara.db. Existing data kept.");
        if(source){
            sourceZip=file;sourceRoot=root;sourceData=data;
            File schema=new File(stage,"packages/server/src/db/schema");
            File index=new File(schema,"index.ts");
            if(index.isFile()){
                java.util.regex.Matcher exports=java.util.regex.Pattern.compile("(?m)^\\s*export\\s*[*]\\s*from\\s*['\"]\\./([a-zA-Z0-9_-]+)[.]js['\"]").matcher(Engine.read(index));
                while(exports.find()){
                    String name=exports.group(1)+".ts";
                    if(!new File(schema,name).isFile()){
                        offerRepair("Missing file: packages/server/src/db/schema/"+name+"\nReferenced by schema/index.ts.");
                        return;
                    }
                }
            }
        }else Files.delete(file.toPath());
        Files.write(pending.toPath(),(data==null?"engine":"engine,data").getBytes("UTF-8"));
        for(String n:Engine.read(pending).split(",")){
            File current=new File(home,n);
            if(current.exists())move(current,new File(work,"old-"+n));
            move(new File(work,n),current);
        }
        Engine.rebuildRequested=Engine.clientRequested=source||cleanImport;
        Engine.skipOnce=true;
        h.runOnUiThread(h::start);
    }
    void move(File src,File dst)throws IOException{
        if(!src.renameTo(dst))throw new IOException("Could not switch "+src.getName());
    }
    void rollback()throws IOException{
        if(!pending.isFile())return;
        String state=Engine.read(pending);
        if(!state.equals("engine")&&!state.equals("engine,data"))throw new IOException("Bad recovery state");
        for(String name:state.split(",")){
            File old=new File(work,"old-"+name),live=new File(home,name),next=new File(work,name);
            if(!next.exists()&&live.exists())move(live,next);
            if(old.exists())move(old,live);
        }
        Files.delete(pending.toPath());
    }
}
