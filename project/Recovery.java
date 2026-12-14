package local.marinara.standalone;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

final class Recovery {
    final File home;
    final ZipOutputStream zip;
    final byte[] buf=new byte[131072];
    final Properties links=new Properties();
    final List<String> issues=new ArrayList<>();
    Recovery(File root,OutputStream stream){
        home=root;
        zip=new ZipOutputStream(new BufferedOutputStream(stream,262144));
        zip.setLevel(1);
    }
    void entry(File f,String name) throws IOException{
        if(Files.isSymbolicLink(f.toPath())){
            try{links.setProperty(name,Files.readSymbolicLink(f.toPath()).toString());}
            catch(IOException e){issues.add(name+": "+e.getMessage());}
            return;
        }
        if(f.isDirectory()){
            zip.putNextEntry(new ZipEntry(name+"/"));zip.closeEntry();
            File[] list=f.listFiles();
            if(list==null){issues.add(name+": unreadable directory");return;}
            for(File child:list)entry(child,name+"/"+child.getName());
        }else if(f.isFile()){
            InputStream in;
            try{in=new FileInputStream(f);}catch(IOException e){issues.add(name+": "+e.getMessage());return;}
            try(InputStream input=in){
                ZipEntry item=new ZipEntry(name);item.setTime(f.lastModified());
                zip.putNextEntry(item);
                while(true){
                    int n;
                    try{n=input.read(buf);}catch(IOException e){issues.add(name+": "+e.getMessage());break;}
                    if(n<0)break;
                    zip.write(buf,0,n);
                }
                zip.closeEntry();
            }
        }
    }
    int write() throws IOException{
        try(ZipOutputStream out=zip){
            File[] files=home.listFiles();
            if(files==null)throw new IOException("Cannot read app files");
            Arrays.sort(files,Comparator.comparingInt(f->f.getName().equals("data")?0:1));
            for(File f:files){
                String name=f.getName();
                if(!Arrays.asList("incoming","update.part","ready","ready.tmp","bin",".marinara-engine").contains(name))
                    entry(f,"files/"+name);
            }
            out.putNextEntry(new ZipEntry("links.properties"));links.store(out,"Symbolic links relative to the recovery root");out.closeEntry();
            out.putNextEntry(new ZipEntry("recovery.txt"));
            out.write(("Private recovery archive. User content is under files/data. This is not an in-app backup.\nUnreadable entries: "+issues.size()+"\n"+String.join("\n",issues)).getBytes("UTF-8"));
            out.closeEntry();
        }
        return issues.size();
    }
}
