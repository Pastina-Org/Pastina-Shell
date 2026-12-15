package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;

final class AppUpdates {
    static final int REQUEST_INSTALL=91,REQUEST_SOURCE=92;
    static final String REPO="Pastina-Org/Pastina-Shell";
    final Main host;
    File pendingApk;
    Runnable pendingContinue;
    AppUpdates(Main host){
        this.host=host;
        int version=installedVersion();
        File directory=new File(host.getCacheDir(),"app-updates");
        File[] downloads=directory.listFiles();
        if(downloads==null)return;
        Pattern filename=Pattern.compile("Pastina-Shell-(\\d{1,10})\\.apk");
        for(File download:downloads){
            Matcher match=filename.matcher(download.getName());
            if(match.matches()&&Long.parseLong(match.group(1))<=version)download.delete();
        }
    }
    interface Result{void done(Release release);}
    static final class Release{
        final String name,page,apk,checksum;
        final int version;
        Release(String name,String page,String apk,String checksum,int version){
            this.name=name;this.page=page;this.apk=apk;this.checksum=checksum;this.version=version;
        }
    }
    int installedVersion(){
        try{return host.getPackageManager().getPackageInfo(host.getPackageName(),0).versionCode;}
        catch(Exception e){return 0;}
    }
    String channel(){return host.getSharedPreferences("app",0).getString("pastinaChannel","stable");}
    void check(Result callback){
        Main.worker.execute(()->{
            Release release=null;
            try{release=findRelease(channel());}catch(Exception ignored){}
            Release result=release;
            host.runOnUiThread(()->callback.done(result));
        });
    }
    Release findRelease(String channel)throws Exception{
        String endpoint="https://api.github.com/repos/"+REPO+"/releases"+("dev".equals(channel)?"?per_page=30":"/latest");
        JSONArray releases;
        Object raw=request(endpoint,false);
        if(raw instanceof JSONObject){
            JSONObject obj=(JSONObject)raw;
            if(obj.optBoolean("draft"))return null;
            if("dev".equals(channel)&&!obj.optBoolean("prerelease"))return null;
            return release(obj,channel);
        }
        if(!(raw instanceof JSONArray))return null;
        releases=(JSONArray)raw;
        for(int i=0;i<releases.length();i++){
            JSONObject obj=releases.optJSONObject(i);
            if(obj==null||obj.optBoolean("draft")||!obj.optBoolean("prerelease"))continue;
            if(!obj.optString("tag_name").startsWith("dev-"))continue;
            Release candidate=release(obj,channel);
            if(candidate!=null)return candidate;
        }
        return null;
    }
    Release release(JSONObject obj,String channel)throws Exception{
        JSONArray assets=obj.optJSONArray("assets");
        if(assets==null)return null;
        Pattern pattern=Pattern.compile("^Pastina-Shell-(\\d+)\\.apk$");
        for(int i=0;i<assets.length();i++){
            JSONObject asset=assets.optJSONObject(i);
            if(asset==null)continue;
            String filename=asset.optString("name");
            Matcher matcher=pattern.matcher(filename);
            if(!matcher.matches())continue;
            int version=Integer.parseInt(matcher.group(1));
            if(version<=installedVersion())return null;
            String checksumUrl="";
            String checksumName=filename+".sha256";
            for(int j=0;j<assets.length();j++){
                JSONObject check=assets.optJSONObject(j);
                if(check!=null&&checksumName.equals(check.optString("name"))){
                    checksumUrl=check.optString("browser_download_url");break;
                }
            }
            
            return new Release(obj.optString("name",filename),obj.optString("html_url"),asset.optString("browser_download_url"),checksumUrl,version);
        }
        return null;
    }
    Object request(String url,boolean text)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
        connection.setConnectTimeout(1500);connection.setReadTimeout(2000);
        connection.setRequestProperty("User-Agent","Pastina-Shell");
        connection.setRequestProperty("Accept",text?"application/octet-stream":"application/vnd.github+json");
        try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[16384];int count,total=0;
            while((count=in.read(buffer))!=-1){total+=count;if(total>2_000_000)throw new IOException("Response too large");out.write(buffer,0,count);}
            byte[] bytes=out.toByteArray();
            String body=new String(bytes,"UTF-8").trim();
            return text?body:body.startsWith("[")?new JSONArray(body):new JSONObject(body);
        }finally{connection.disconnect();}
    }
    boolean enabled(){return host.getSharedPreferences("app",0).getBoolean("inAppUpdates",false);}
    void checkBeforeStart(Runnable proceed){
        host.status("Checking for Pastina updates…");
        check(release->{
            if(release==null){proceed.run();return;}
            boolean automatic=host.getSharedPreferences("app",0).getBoolean("autoDownloadPastina",false);
            if(enabled()&&automatic&&!release.checksum.isEmpty())download(release,true,proceed);else offer(release,proceed);
        });
    }
    void offer(Release release,Runnable proceed){
        boolean local=enabled()&&!release.checksum.isEmpty();
        AlertDialog.Builder prompt=new AlertDialog.Builder(host).setTitle("Pastina update available")
            .setMessage("Pastina Shell "+release.version+" is available. Open GitHub to download and install the APK yourself. "+(local?"Or let Pastina download it and open Android’s installer.":"For in-app downloads, opt in under Dock settings.")+"")
            .setPositiveButton("Open GitHub",(d,w)->{openPage(release.page);proceed.run();})

            .setNegativeButton("Later",(d,w)->proceed.run()).setOnCancelListener(d->proceed.run());
        if(local)prompt.setNeutralButton("Use Pastina",(d,w)->download(release,false,proceed));
        prompt.show();
    }
    void openPage(String page){
        try{host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(page)));}
        catch(Exception e){Toast.makeText(host,"Could not open the Pastina release page.",Toast.LENGTH_LONG).show();}
    }
    void checkNow(){
        check(release->{
            if(release==null){Toast.makeText(host,"No newer signed build is available on this channel.",Toast.LENGTH_LONG).show();return;}
            boolean automatic=host.getSharedPreferences("app",0).getBoolean("autoDownloadPastina",false);
            if(enabled()&&automatic&&!release.checksum.isEmpty())download(release,true,()->{});else offer(release,()->{});
        });
    }
    void chooseChannel(){
        String[] choices={"Stable releases","Development builds"};
        int selected="dev".equals(channel())?1:0;
        new AlertDialog.Builder(host).setTitle("Pastina build channel")
            .setSingleChoiceItems(choices,selected,(dialog,index)->{
                dialog.dismiss();
                if(index==selected){checkNow();return;}
                if(index==1)new AlertDialog.Builder(host).setTitle("Use development builds?")
                    .setMessage("Development builds can contain unfinished features or bugs. Pastina can install them only when a signed dev build is published. Android will ask before installing, and you may need to wait for a newer stable build to switch back.")
                    .setPositiveButton("Check dev builds",(d,w)->setChannel("dev"))
                    .setNegativeButton("Cancel",null).show();
                else setChannel("stable");
            }).setNegativeButton("Close",null).show();
    }
    void setChannel(String value){
        host.getSharedPreferences("app",0).edit().putString("pastinaChannel",value).apply();
        checkNow();
    }
    void download(Release release,boolean automatic,Runnable proceed){
        AlertDialog progress=new AlertDialog.Builder(host).setTitle("Downloading Pastina")
            .setMessage("Downloading and verifying the APK…").setCancelable(false).show();
        Main.worker.execute(()->{
            File apk=null;String failure=null;
            try{
                File dir=new File(host.getCacheDir(),"app-updates");dir.mkdirs();
                apk=new File(dir,"Pastina-Shell-"+release.version+".apk");
                String expected=checksum(release.checksum);
                downloadFile(release.apk,apk);
                String actual=digest(apk);
                if(!expected.equalsIgnoreCase(actual))throw new IOException("The APK checksum did not match.");
                verifyApk(apk,release.version);
            }catch(Exception e){failure=e.getMessage()==null?"Update download failed.":e.getMessage();}
            File ready=apk;String problem=failure;
            host.runOnUiThread(()->{
                progress.dismiss();
                if(problem!=null){if(ready!=null)ready.delete();Toast.makeText(host,problem,Toast.LENGTH_LONG).show();proceed.run();return;}
                new AlertDialog.Builder(host).setTitle("Pastina update ready")
                    .setMessage(automatic?"The new APK was downloaded and verified. Android still requires your approval to install it.":"The APK was downloaded and verified. Android will ask you to approve the installation.")
                    .setPositiveButton("Install",(d,w)->install(ready,proceed))
                    .setNegativeButton("Later",(d,w)->{ready.delete();proceed.run();})
                    .setOnCancelListener(d->{ready.delete();proceed.run();}).show();
            });
        });
    }
    String checksum(String url)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
        connection.setConnectTimeout(10000);connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent","Pastina-Shell");
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(connection.getInputStream(),"UTF-8"))){
            String line=reader.readLine();
            if(line==null)throw new IOException("Release checksum is missing.");
            Matcher matcher=Pattern.compile("(?i)\\b([0-9a-f]{64})\\b").matcher(line);
            if(!matcher.find())throw new IOException("Release checksum is invalid.");
            return matcher.group(1);
        }finally{connection.disconnect();}
    }
    void downloadFile(String url,File destination)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
        connection.setConnectTimeout(15000);connection.setReadTimeout(60000);
        connection.setRequestProperty("User-Agent","Pastina-Shell");
        try(InputStream in=connection.getInputStream();FileOutputStream out=new FileOutputStream(destination)){
            byte[] buffer=new byte[65536];int count;long total=0;
            while((count=in.read(buffer))!=-1){total+=count;if(total>700_000_000L)throw new IOException("APK is larger than expected.");out.write(buffer,0,count);}
            if(total==0)throw new IOException("The APK download was empty.");
        }finally{connection.disconnect();}
    }
    String digest(File file)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(file)){
            byte[] buffer=new byte[65536];int count;
            while((count=in.read(buffer))!=-1)digest.update(buffer,0,count);
        }
        StringBuilder out=new StringBuilder();
        for(byte b:digest.digest())out.append(String.format(Locale.ROOT,"%02x",b&255));
        return out.toString();
    }
    String signer(PackageInfo info)throws Exception{
        Signature[] signatures;
        if(Build.VERSION.SDK_INT>=28){
            if(info.signingInfo==null)return "";
            signatures=info.signingInfo.getApkContentsSigners();
        }else signatures=info.signatures;
        if(signatures==null||signatures.length==0)return "";
        ArrayList<String> values=new ArrayList<>();
        for(Signature signature:signatures){
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(signature.toByteArray());
            StringBuilder value=new StringBuilder();
            for(byte b:hash)value.append(String.format(Locale.ROOT,"%02x",b&255));
            values.add(value.toString());
        }
        Collections.sort(values);
        return String.join(",",values);
    }
    void verifyApk(File apk,int version)throws Exception{
        PackageManager pm=host.getPackageManager();
        PackageInfo downloaded=pm.getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo installed=pm.getPackageInfo(host.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(downloaded==null||!host.getPackageName().equals(downloaded.packageName)||downloaded.versionCode!=version)
            throw new IOException("The release APK does not match this Pastina update.");
        if(!signer(installed).equals(signer(downloaded)))throw new IOException("This APK was signed with a different key and cannot update this installation.");
        if(version<=installed.versionCode)throw new IOException("The APK is not newer than the installed version.");
    }
    void install(File apk,Runnable proceed){
        pendingApk=apk;pendingContinue=proceed;
        if(Build.VERSION.SDK_INT>=26&&!host.getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(host).setTitle("Allow Pastina to open the installer")
                .setMessage("Android requires you to allow Pastina Shell to request APK installations. This does not install updates silently; Android will show its own confirmation.")
                .setPositiveButton("Open Android settings",(d,w)->{
                    try{host.startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+host.getPackageName())),REQUEST_SOURCE);}
                    catch(Exception e){finishPending();}
                }).setNegativeButton("Cancel",(d,w)->finishPending()).setOnCancelListener(d->finishPending()).show();
            return;
        }
        launchInstaller();
    }
    void launchInstaller(){
        if(pendingApk==null){finishPending();return;}
        try{
            Uri uri=BackupUpload.publishApk(host,pendingApk);
            Intent intent=new Intent(Intent.ACTION_INSTALL_PACKAGE);
            intent.setDataAndType(uri,"application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.putExtra(Intent.EXTRA_RETURN_RESULT,true);
            host.startActivityForResult(intent,REQUEST_INSTALL);
        }catch(Exception e){
            Toast.makeText(host,"Android could not open the APK installer.",Toast.LENGTH_LONG).show();
            finishPending();
        }
    }
    boolean activityResult(int request){
        if(request==REQUEST_SOURCE){
            if(Build.VERSION.SDK_INT>=26&&host.getPackageManager().canRequestPackageInstalls())launchInstaller();else finishPending();
            return true;
        }
        if(request==REQUEST_INSTALL){finishPending();return true;}
        return false;
    }
    void finishPending(){
        File file=pendingApk;pendingApk=null;
        Runnable callback=pendingContinue;pendingContinue=null;
        if(file!=null&&file.exists())file.delete();
        if(callback!=null)callback.run();
    }
}
