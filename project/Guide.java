package local.marinara.standalone;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class Guide {
    static final String[] names={"assistant.md","developer.md","android.md","recovery.md","models.md"};
    static Path checked(Path home,String relative)throws IOException{
        Path target=home;
        for(String part:relative.split("/")){
            target=target.resolve(part);
            if(Files.isSymbolicLink(target))throw new IOException("Guide link refused: "+relative);
        }
        return target;
    }
    static Path destination(Path home,String name)throws IOException{
        return checked(home,name.equals("assistant.md")?"engine/packages/server/dist/assets/mari-skills/pastina-shell.md":"engine/docs/pastina-shell/"+name);
    }
    static void verifyOwned(Path path)throws IOException{
        if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return;
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>262144)
            throw new IOException("Unexpected guide file: "+path.getFileName());
        String text=new String(Files.readAllBytes(path),StandardCharsets.UTF_8);
        if(!text.startsWith("---\nname: Pastina Shell for Android\n")&&!text.startsWith("# Pastina Shell ")&&!text.startsWith("# Local models and llama.cpp in Pastina Shell\n"))
            throw new IOException("Unrecognized guide file preserved: "+path.getFileName());
    }
    static void unpublish(Path home)throws IOException{
        home=home.toRealPath();
        for(String name:names)verifyOwned(destination(home,name));
        for(String name:names)Files.deleteIfExists(destination(home,name));
        try{Files.deleteIfExists(checked(home,"engine/docs/pastina-shell"));}
        catch(DirectoryNotEmptyException ignored){}
    }
    static void publish(Path home,int edge,boolean hide,boolean grip,boolean bash) throws IOException{
        String[] sides={"bottom","top","left","right"};
        String[] directions={"up","down","right","left"};
        if(edge<0||edge>3)edge=0;
        home=home.toRealPath();
        if(!Files.isDirectory(checked(home,"engine")))throw new IOException("Missing engine");
        for(String name:names){
            String template=new String(Files.readAllBytes(checked(home,"pastina-guide/"+name)),StandardCharsets.UTF_8);
            String reveal=hide?"Swipe "+directions[edge]+" from the "+sides[edge]+" edge"+(grip?" or tap the handle.":"."):"The dock stays visible.";
            String content=template.replace("{{dock}}","The dock is on the "+sides[edge]+".")
                .replace("{{reveal}}",reveal).replace("{{bash}}",bash?"on":"off");
            Path dest=destination(home,name);
            verifyOwned(dest);
            Files.createDirectories(dest.getParent());
            byte[] bytes=content.getBytes(StandardCharsets.UTF_8);
            if(Files.exists(dest)&&Files.size(dest)==bytes.length&&Arrays.equals(bytes,Files.readAllBytes(dest)))continue;
            Path temp=Files.createTempFile(dest.getParent(),".pastina-",".tmp");
            try{
                Files.write(temp,bytes);
                Files.move(temp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(temp);}
        }
    }
}
