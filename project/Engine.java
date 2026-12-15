package local.marinara.standalone;
import android.content.Context;
import android.system.Os;
import org.json.JSONObject;
import java.io.*;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.*;
import java.util.zip.*;

final class Engine {
    static volatile Process child;
    static volatile String origin, token;
    static volatile String session="";
    static final SecureRandom rng=new SecureRandom();
    static String read(File f) throws IOException {
        return new String(Files.readAllBytes(f.toPath()),"UTF-8").trim();
    }
    static void remove(File file) throws IOException {
        if(!Files.isSymbolicLink(file.toPath()) && file.isDirectory()){
            File[] contents=file.listFiles();
            if(contents!=null) for(File f:contents) remove(f);
        }
        Files.deleteIfExists(file.toPath());
    }
    static volatile String guideError="";
    static synchronized void publishGuide(Context c){
        android.content.SharedPreferences dock=c.getSharedPreferences("dock",0);
        try{
            Guide.publish(c.getFilesDir().toPath(),dock.getInt("edge",0),dock.getBoolean("auto",true),dock.getBoolean("grip",true),bash);
            guideError="";
        }catch(IOException e){
            guideError=e.toString();
            android.util.Log.w("Pastina","Guide unavailable",e);
        }
        try{Files.write(new File(c.getFilesDir(),"guide.log").toPath(),
                (guideError.isEmpty()?"Published four documents and one Mari skill.":"Guide unavailable: "+guideError).getBytes("UTF-8"));}
        catch(IOException e){android.util.Log.w("Pastina","Guide log unavailable",e);}
    }
    static void restorePackageDependency(Context context,File root)throws Exception{
        File server=new File(root,"packages/server");
        File dependency=new File(server,"node_modules/pino-pretty");
        if(dependency.exists())return;
        JSONObject bundled=new JSONObject(read(new File(server,"package.json")));
        JSONObject dependencies=bundled.optJSONObject("dependencies");
        if(dependencies==null||!"^13.2.0".equals(dependencies.optString("pino-pretty")))return;
        JSONObject links=null;
        String prefix=root.getCanonicalPath()+"/";
        try(ZipInputStream archive=new ZipInputStream(context.getAssets().open("package-dependency.zip"))){
            ZipEntry entry;
            byte[] buffer=new byte[65536];
            while((entry=archive.getNextEntry())!=null){
                if(entry.getName().equals("links.json")){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    int n;
                    while((n=archive.read(buffer))!=-1)bytes.write(buffer,0,n);
                    links=new JSONObject(bytes.toString("UTF-8"));
                    continue;
                }
                File file=new File(root,entry.getName());
                if(!file.getCanonicalPath().startsWith(prefix))throw new IOException("Invalid dependency archive path");
                if(Files.exists(file.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS))continue;
                Files.createDirectories(file.toPath().getParent());
                File temporary=File.createTempFile(".dependency-",".tmp",file.getParentFile());
                try{
                    try(OutputStream out=new FileOutputStream(temporary)){
                        int n;
                        while((n=archive.read(buffer))!=-1)out.write(buffer,0,n);
                    }
                    Files.move(temporary.toPath(),file.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                }finally{Files.deleteIfExists(temporary.toPath());}
            }
        }
        if(links==null)throw new IOException("Missing dependency links");
        Iterator<String> names=links.keys();
        while(names.hasNext()){
            String name=names.next();
            if(!name.equals("packages/server/node_modules/pino-pretty"))
                addDependencyLink(root,prefix,name,links.getString(name));
        }
        addDependencyLink(root,prefix,"packages/server/node_modules/pino-pretty",links.getString("packages/server/node_modules/pino-pretty"));
    }
    static void addDependencyLink(File root,String prefix,String name,String target)throws Exception{
        File file=new File(root,name);
        if(Files.exists(file.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS))return;
        if(!file.getCanonicalPath().startsWith(prefix)||!new File(file.getParentFile(),target).getCanonicalPath().startsWith(prefix))
            throw new IOException("Invalid dependency link");
        Files.createDirectories(file.toPath().getParent());
        Os.symlink(target,file.toString());
    }
    static void install(Context c,File root) throws Exception {
        File marker=new File(root,".installed");
        String version=String.valueOf(c.getPackageManager().getPackageInfo(c.getPackageName(),0).lastUpdateTime);
        restore(c.getFilesDir());
        if(marker.isFile())return;
        if(root.exists() && !root.renameTo(new File(c.getFilesDir(),"partial-"+System.currentTimeMillis())))
            throw new IOException("Unable to preserve incomplete installation");
        root.mkdirs();
        byte[] buf=new byte[65536];
        try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(c.getAssets().open("engine.zip"),131072))){
            ZipEntry e;
            while((e=in.getNextEntry())!=null){
                File f=new File(root,e.getName());
                if(!f.getCanonicalPath().startsWith(root.getCanonicalPath()+"/"))throw new IOException("Invalid archive");
                f.getParentFile().mkdirs();
                try(FileOutputStream out=new FileOutputStream(f)){
                    int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);
                }
            }
        }
        JSONObject links=new JSONObject(read(new File(root,"links.json")));
        Iterator<String> names=links.keys();
        while(names.hasNext()){
            String name=names.next();
            File f=new File(root,name);
            f.getParentFile().mkdirs();
            Os.symlink(links.getString(name),f.toString());
        }
        Files.write(marker.toPath(),version.getBytes("UTF-8"));
    }
    static volatile boolean bash,checkOnce,skipOnce,rebuildRequested,clientRequested;
    static ProcessBuilder tool(Context c,String... args){
        File home=c.getFilesDir(),root=new File(home,"engine"),bin=new File(home,"bin");
        ProcessBuilder pb=new ProcessBuilder(args).directory(root).redirectErrorStream(true);
        Map<String,String> env=pb.environment();
        env.put("LD_LIBRARY_PATH",bin+":"+c.getApplicationInfo().nativeLibraryDir);
        env.put("MARINARA_SIDECAR_USE_SYSTEM_LLAMA","1");
        env.put("PATH",bin+":/system/bin:/system/xbin");
        env.put("HOME",home.toString());
        env.put("TMPDIR",c.getCacheDir().toString());
        env.put("SHELL",bin+"/bash");
        env.put("NODE_EXTRA_CA_CERTS",root+"/cert.pem");
        env.put("SSL_CERT_FILE",root+"/cert.pem");
        env.put("OPENSSL_CONF","/dev/null");
        env.put("DATA_DIR",home+"/data");
        env.put("PORT",""+c.getSharedPreferences("app",0).getInt("port",7860));
        return pb;
    }
    static void compile(Context c,boolean restore) throws Exception{
        File home=c.getFilesDir(),log=new File(home,"build.log");
        boolean ui=!restore&&clientRequested;
        if(ui)for(String name:new String[]{"ui.gz","client.cjs"})try(InputStream in=c.getAssets().open(name)){Files.copy(in,new File(home,name).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
        phase=ui?"Rebuilding server and interface…":restore?"Restoring previous build…":"Rebuilding shared and server packages…";
        ProcessBuilder job=tool(c,home+"/bin/node",home+"/rebuild.cjs",restore?"restore":c.getApplicationInfo().nativeLibraryDir+"/libesbuild.so",ui?"client":"server");
        Process p=job.redirectOutput(restore?ProcessBuilder.Redirect.appendTo(log):ProcessBuilder.Redirect.to(log)).start();
        if(!p.waitFor(600,java.util.concurrent.TimeUnit.SECONDS)){
            p.destroyForcibly();p.waitFor();throw new IOException("Build timed out. Check the build log.");
        }
        if(p.exitValue()!=0){
            String msg=read(log);
            throw new IOException("Build failed. Check Developer tools for the full log.\n"+msg.substring(Math.max(0,msg.length()-1200)));
        }
    }
    static volatile String notice="",phase="";
    static void restore(File home) throws IOException{
        File root=new File(home,"engine"),old=new File(home,"previous");
        if(!root.exists()&&old.exists()&&!old.renameTo(root))throw new IOException("Could not restore interrupted update");
    }
    static synchronized void stop() throws Exception{
        Process p=child;
        if(p!=null&&p.isAlive()){
            p.destroy();
            if(!p.waitFor(8,java.util.concurrent.TimeUnit.SECONDS)){
                p.destroyForcibly();
                if(!p.waitFor(5,java.util.concurrent.TimeUnit.SECONDS))throw new IOException("Server is still running");
            }
        }
        token=null;bash=false;
    }
    static void update(Context c,File home,File bin,Map<String,String> env) throws Exception{
        if(skipOnce||(!checkOnce&&c.getSharedPreferences("app",0).getBoolean("skip",false)))return;
        phase="Checking for stable Marinara releases…";
        File log=new File(home,"update.log");
        ProcessBuilder job=new ProcessBuilder(bin+"/node",home+"/update.cjs").directory(home).redirectErrorStream(true).redirectOutput(log);
        for(String k:new String[]{"LD_LIBRARY_PATH","PATH","TMPDIR","HOME","NODE_EXTRA_CA_CERTS","SSL_CERT_FILE","OPENSSL_CONF"})job.environment().put(k,env.get(k));
        Process updater=job.start();
        long start=android.os.SystemClock.elapsedRealtime();
        while(!updater.waitFor(300,java.util.concurrent.TimeUnit.MILLISECONDS)){
            if(log.length()>0)phase="Preparing an engine update…\nThis can take several minutes.";
            if(skipOnce||android.os.SystemClock.elapsedRealtime()-start>1800000){
                updater.destroyForcibly();updater.waitFor();break;
            }
        }
        restore(home);
        if(updater.exitValue()!=0)notice=skipOnce?"Update skipped":"Update unavailable. Using the installed engine.";
        else if(log.length()>0)notice="Updated Marinara. Previous files retained for recovery.";
        File part=new File(home,"update.part");
        if(part.exists())part.delete();
    }
    static synchronized void sendCommand(String command) throws IOException{
        if(child==null||!child.isAlive())throw new IOException();
        OutputStream pipe=child.getOutputStream();
        pipe.write((command+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        pipe.flush();
    }
    static synchronized void toggle(boolean on) throws IOException{
        sendCommand(on?"enable":"disable");
        bash=on;
    }
    static void registerLlama(Context c,File home,String lib) throws Exception{
        File runtime=new File(home,"data/sidecar-runtime");
        File record=new File(runtime,"current.json"),dir=new File(runtime,"pastina-llama");
        if(!dir.getCanonicalPath().equals(dir.getAbsolutePath()))throw new IOException("Unexpected runtime link");
        if(record.exists()&&!"pastina-llama".equals(new JSONObject(read(record)).optString("directoryName")))return;
        dir.mkdirs();
        File server=new File(dir,"llama-server");
        if(Files.isSymbolicLink(server.toPath()))Files.delete(server.toPath());
        Os.symlink(lib+"/libpastina-llama.so",server.toString());
        byte[] bytes;
        try(InputStream in=c.getAssets().open("llama/runtime.json")){
            bytes=new byte[in.available()];new DataInputStream(in).readFully(bytes);
        }
        JSONObject meta=new JSONObject(new String(bytes,"UTF-8"));
        meta.put("installedAt",java.time.Instant.ofEpochMilli(c.getPackageManager().getPackageInfo(c.getPackageName(),0).lastUpdateTime).toString());
        java.nio.file.Path tmp=Files.createTempFile(runtime.toPath(),"pending-",".json");
        try{
            Files.write(tmp,meta.toString().getBytes("UTF-8"));
            Files.move(tmp,record.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    static synchronized void resumeServer(Context c) throws Exception {
        boolean previous=skipOnce;
        skipOnce=true;
        try{launch(c);}finally{skipOnce=previous;}
    }
    static synchronized void launch(Context c) throws Exception {
        if(child!=null && child.isAlive() && token!=null)return;
        File home=c.getFilesDir(), root=new File(home,"engine"), bin=new File(home,"bin");
        notice="";phase="Preparing Marinara…";
        bash=false;
        token=null;
        install(c,root);
        for(String name:new String[]{"probe.cjs","whisper.cjs","start.cjs","gateway.mjs","update.cjs","tar.cjs","rebuild.cjs"}){
            try(InputStream in=c.getAssets().open(name)){
                Files.copy(in,new File(home,name).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        File guide=new File(home,"pastina-guide");
        guide.mkdirs();
        for(String name:Guide.names){
            try(InputStream in=c.getAssets().open("guide/"+name)){
                Files.copy(in,new File(guide,name).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        bin.mkdirs();
        JSONObject libs=new JSONObject(read(new File(root,"native.json")));
        libs.put("llama-server","libpastina-llama.so");
        libs.put("which","libpastina-which.so");
        Iterator<String> names=libs.keys();
        String lib=c.getApplicationInfo().nativeLibraryDir;
        while(names.hasNext()){
            String name=names.next();
            File f=new File(bin,name);
            Files.deleteIfExists(f.toPath());
            Os.symlink(lib+"/"+libs.getString(name),f.toString());
        }
        try{registerLlama(c,home,lib);}
        catch(Exception e){android.util.Log.w("Pastina","Could not register secondary model runtime",e);}
        android.content.SharedPreferences prefs=c.getSharedPreferences("app",0);
        int port=prefs.getInt("port",15000+rng.nextInt(30000));
        prefs.edit().putInt("port",port).apply();
        origin="http://127.0.0.1:"+port;
        File ready=new File(home,"ready"), log=new File(home,"boot.log");
        Files.deleteIfExists(ready.toPath());
        StringBuilder secret=new StringBuilder();
        for(int i=0;i<64;i++)secret.append("0123456789abcdef".charAt(rng.nextInt(16)));
        File secretFile=new File(home,".marinara-engine/android-secret");
        secretFile.getParentFile().mkdirs();
        Files.write(secretFile.toPath(),secret.toString().getBytes("UTF-8"));
        ProcessBuilder pb=new ProcessBuilder(bin+"/node","-r",home+"/start.cjs","dist/index.js");
        pb.directory(new File(root,"packages/server")).redirectErrorStream(true).redirectOutput(log);
        Map<String,String> env=pb.environment();
        env.put("LD_LIBRARY_PATH",bin+":"+c.getApplicationInfo().nativeLibraryDir);
        env.put("MARINARA_SIDECAR_USE_SYSTEM_LLAMA","1");
        env.put("PATH",bin+":/system/bin:/system/xbin");
        env.put("HOME",home.toString());
        env.put("TMPDIR",c.getCacheDir().toString());
        env.put("SHELL",bin+"/bash");

        env.put("NODE_EXTRA_CA_CERTS",root+"/cert.pem");
        env.put("SSL_CERT_FILE",root+"/cert.pem");
        env.put("OPENSSL_CONF","/dev/null");
        env.put("DATA_DIR",home+"/data");
        env.put("APP_READY",ready.toString());
        env.put("NODE_ENV","production");
        env.put("HOST","127.0.0.1");
        env.put("MARINARA_ANDROID_SECRET",secret.toString());
        env.put("PORT",""+port);
        boolean building=rebuildRequested;
        rebuildRequested=false;
        File work=new File(root,".local-build"),pending=new File(work,"pending");
        try{
            if(pending.exists()){
                compile(c,true);
                skipOnce=true;
                notice="Restored previous build after an incomplete restart.";
            }
            if(building){
                skipOnce=true;
                compile(c,false);
            }else if(!skipOnce&&(checkOnce||!c.getSharedPreferences("app",0).getBoolean("skip",false))){
                try{Guide.unpublish(home.toPath());}
                catch(IOException error){
                    notice="Update skipped. Could not remove Pastina guide: "+error.getMessage();
                    skipOnce=true;
                }
                if(!skipOnce)update(c,home,bin,env);
            }
        }finally{publishGuide(c);}
        try{restorePackageDependency(c,root);}
        catch(Exception error){android.util.Log.w("Pastina","Could not restore package runtime dependency",error);}
        phase="Starting the local server…";
        try{
            child=pb.start();
            for(int i=0;i<1800;i++){
                if(!child.isAlive()){
                    String msg=read(log);
                    throw new IOException("Server exited ("+child.exitValue()+")\n"+msg.substring(Math.max(0,msg.length()-1800)));
                }
                if(ready.exists()){
                    String value=read(ready);
                    if(!value.matches("[0-9a-f]{64}"))throw new IOException("Invalid session");
                    if(building){
                        Files.deleteIfExists(pending.toPath());
                        try{remove(work);}catch(IOException ignored){}
                        notice=clientRequested?"Server and interface rebuilt. Updates skipped.":"Engine rebuilt. Updates skipped.";
                    }
                    session="Server ready since "+java.text.DateFormat.getDateTimeInstance().format(new Date());
                    token=value;
                    return;
                }
                Thread.sleep(100);
            }
            throw new IOException("Server startup timed out");
        }catch(Exception e){
            stop();
            if(building&&pending.exists()){
                try{compile(c,true);}finally{publishGuide(c);}
                throw new IOException("New server failed to start. Previous build restored. Your source edits remain.\n"+e.getMessage(),e);
            }
            throw e;
        }
    }
}
