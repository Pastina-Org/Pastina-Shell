package local.marinara.standalone;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.json.JSONObject;

final class BashBackup {
    final File dir;
    final String origin,token;
    volatile boolean cancelled;
    BashBackup(File dir,String origin,String token){
        this.dir=dir;this.origin=origin;this.token=token;
    }
    static boolean safe(File dir){
        return !Files.isSymbolicLink(dir.toPath())&&dir.isDirectory();
    }
    static File[] list(File dir){
        if(!safe(dir))return new File[0];
        File[] files=dir.listFiles(f->f.getName().matches("marinara-before-bash-[0-9]{13}[.]zip[.]gz")
            &&Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS));
        if(files==null)return new File[0];
        Arrays.sort(files,Comparator.reverseOrder());
        return files;
    }
    void check()throws IOException{
        if(cancelled||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }
    HttpURLConnection connect(String path,boolean post)throws IOException{
        check();
        if(origin==null||!origin.matches("http://127[.]0[.]0[.]1:[0-9]+")||token==null)throw new IOException("No local session");
        HttpURLConnection c=(HttpURLConnection)new URL(origin+path).openConnection(Proxy.NO_PROXY);
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(10000);c.setReadTimeout(60000);c.setUseCaches(false);
        c.setRequestProperty("Cookie","MarinaraAndroidSession="+token);
        c.setRequestProperty("Origin",origin);
        c.setRequestProperty("Accept-Encoding","identity");
        try{
            if(post){
                c.setDoOutput(true);c.setFixedLengthStreamingMode(2);
                c.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=c.getOutputStream()){out.write(new byte[]{123,125});}
            }
            int code=c.getResponseCode();
            if(code!=200&&code!=202)throw new IOException("Backup request failed (HTTP "+code+")");
            return c;
        }catch(IOException e){c.disconnect();throw e;}
    }
    JSONObject json(String path,boolean post)throws Exception{
        HttpURLConnection c=connect("/api/backup/download/"+path,post);
        try(InputStream in=c.getInputStream()){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){
                if(out.size()+n>65536)throw new IOException("Invalid response");
                out.write(buf,0,n);
            }
            return new JSONObject(out.toString("UTF-8"));
        }finally{c.disconnect();}
    }
    static void verify(File file,BashBackup job)throws IOException{
        try(ZipFile zip=new ZipFile(file)){
            byte[] buf=new byte[131072];boolean content=false;
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()){
                ZipEntry entry=entries.nextElement();
                if(entry.isDirectory())continue;
                CRC32 crc=new CRC32();long count=0;
                try(InputStream in=zip.getInputStream(entry)){
                    int n;
                    while((n=in.read(buf))!=-1){
                        if(job!=null)job.check();
                        crc.update(buf,0,n);count+=n;
                    }
                }
                if(crc.getValue()!=entry.getCrc()||count!=entry.getSize())throw new IOException("Corrupt backup");
                if(count>0&&entry.getName().contains("/storage/"))content=true;
            }
            if(!content)throw new IOException("Missing Marinara data");
        }
    }
    static InputStream unpack(File file)throws IOException{
        InputStream in=new FileInputStream(file);
        try{return new GZIPInputStream(in,131072);}
        catch(IOException error){in.close();throw error;}
    }
    static void export(File file,OutputStream out)throws IOException{
        try(InputStream in=unpack(file)){
            byte[] buf=new byte[131072];int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
    }
    void compress(File src,File dest)throws Exception{
        if(!dest.createNewFile())throw new IOException("Cannot prepare compressed backup");
        java.security.MessageDigest hash=java.security.MessageDigest.getInstance("SHA-256");
        byte[] buf=new byte[131072];int n;
        try(InputStream in=new FileInputStream(src);FileOutputStream file=new FileOutputStream(dest);
                GZIPOutputStream out=new GZIPOutputStream(file,131072)){
            while((n=in.read(buf))!=-1){
                check();hash.update(buf,0,n);out.write(buf,0,n);
            }
            out.finish();file.getFD().sync();
        }
        byte[] expected=hash.digest();
        try(InputStream in=unpack(dest)){
            while((n=in.read(buf))!=-1){check();hash.update(buf,0,n);}
        }
        if(!java.security.MessageDigest.isEqual(expected,hash.digest()))throw new IOException("Compression verification failed");
    }
    void create()throws Exception{
        if(!dir.mkdir()&&!safe(dir))throw new IOException("Backup directory unavailable");
        File tmp=new File(dir,"pending.tmp");
        File packed=new File(dir,"compressing.tmp");
        Files.deleteIfExists(packed.toPath());
        Files.deleteIfExists(tmp.toPath());
        String id=json("start",true).getString("jobId");
        if(!id.matches("[A-Za-z0-9_-]+"))throw new IOException("Invalid job ID");
        long started=System.nanoTime();
        JSONObject status;
        while(true){
            check();
            status=json("status/"+id,false);
            String state=status.getString("status");
            if("ready".equals(state))break;
            if(!"preparing".equals(state)||System.nanoTime()-started>900000000000L)throw new IOException("Backup not ready");
            Thread.sleep(1500);
        }
        if(status.optInt("omittedCount",0)!=0)throw new IOException("Marinara skipped files");
        long size=status.getLong("size");
        String url=status.getString("downloadUrl");
        if(!url.matches("/api/backup/download/file/"+id+"[?]token=[a-zA-Z0-9_-]+")||size<=0)throw new IOException("Invalid download");
        if(dir.getUsableSpace()<size+16777216L)throw new IOException("Not enough storage");
        HttpURLConnection c=connect(url,false);
        try{
            if(!String.valueOf(c.getContentType()).startsWith("application/zip")||c.getHeaderFieldInt("X-Marinara-Backup-Omitted-Count",0)!=0)
                throw new IOException("Incomplete archive");
            if(!tmp.createNewFile())throw new IOException("Cannot create backup");
            try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                byte[] buf=new byte[131072];int n;long count=0;
                while((n=in.read(buf))!=-1){
                    check();count+=n;
                    if(count>size)throw new IOException("Unexpected archive size");
                    out.write(buf,0,n);
                }
                if(count!=size)throw new IOException("Incomplete archive");
                out.getFD().sync();
            }
            verify(tmp,this);
            compress(tmp,packed);
            check();
            File[] old=list(dir);
            File dest=new File(dir,"marinara-before-bash-"+System.currentTimeMillis()+".zip.gz");
            if(dest.exists())throw new IOException("Duplicate timestamp");
            Files.move(packed.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
            for(int i=1;i<old.length;i++)Files.deleteIfExists(old[i].toPath());
        }finally{c.disconnect();Files.deleteIfExists(tmp.toPath());Files.deleteIfExists(packed.toPath());}
    }
}
