package local.marinara.standalone;

import android.content.Context;
import android.content.SharedPreferences;
import com.k2fsa.sherpa.onnx.WaveData;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.util.*;

final class PocketVoices {
    static final int LIMIT=24*1024*1024;
    final File directory;
    final SharedPreferences names;

    PocketVoices(Context context){
        directory=new File(context.getNoBackupFilesDir(),"pocket-references");
        names=context.getSharedPreferences("pocket_references",Context.MODE_PRIVATE);
    }
    synchronized Map<String,String> list(){
        Map<String,String> result=new TreeMap<>();
        for(Map.Entry<String,?> entry:names.getAll().entrySet()){
            String id=entry.getKey();
            if(id.matches("voice-[a-f0-9]{12}")&&entry.getValue() instanceof String&&file(id).isFile())
                result.put(id,(String)entry.getValue());
        }
        return result;
    }
    synchronized String add(String name,WaveData audio)throws IOException{
        validateName(name);
        if(list().size()>=32)throw new IOException("Delete a voice before adding another. The limit is 32.");
        Files.createDirectories(directory.toPath());
        String id;
        do{id="voice-"+UUID.randomUUID().toString().replace("-","").substring(0,12);}
        while(Files.exists(file(id).toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS));
        File target=file(id),temporary=File.createTempFile("voice-",".tmp",directory);
        try{
            Files.write(temporary.toPath(),PocketTts.wav(audio.getSamples(),audio.getSampleRate()));
            Files.move(temporary.toPath(),target.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            if(!names.edit().putString(id,name).commit()){
                Files.deleteIfExists(target.toPath());
                throw new IOException("Could not save the voice name.");
            }
            return id;
        }finally{Files.deleteIfExists(temporary.toPath());}
    }
    synchronized void rename(String id,String name)throws IOException{
        validateName(name);
        if(!list().containsKey(id)||!names.edit().putString(id,name).commit())throw new IOException("Could not rename the voice.");
    }
    synchronized void delete(String id)throws IOException{
        if(!list().containsKey(id))return;
        Files.deleteIfExists(file(id).toPath());
        if(!names.edit().remove(id).commit())throw new IOException("Could not remove the voice name.");
    }
    synchronized WaveData load(String id)throws IOException{
        if(!list().containsKey(id))return null;
        try(InputStream in=new FileInputStream(file(id))){return decode(in);}
    }
    private File file(String id){return new File(directory,id+".wav");}
    static void validateName(String name)throws IOException{
        if(name.isEmpty()||name.length()>60||name.chars().anyMatch(Character::isISOControl))
            throw new IOException("Enter a voice name of 1–60 characters.");
    }
    static WaveData decode(InputStream in)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] block=new byte[65536];
        for(int n;(n=in.read(block))!=-1;){
            if(bytes.size()+n>LIMIT)throw new IOException("WAV file is too large.");
            bytes.write(block,0,n);
        }
        ByteBuffer wav=ByteBuffer.wrap(bytes.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
        if(wav.remaining()<12||wav.getInt()!=0x46464952)throw formatError();
        long end=(wav.getInt()&0xffffffffL)+8;
        if(wav.getInt()!=0x45564157||end>wav.limit()||end<12)throw formatError();
        int channels=0,rate=0,start=-1,length=0;
        while(wav.position()+8<=end){
            int kind=wav.getInt(),size=wav.getInt(),offset=wav.position();
            long next=(long)offset+size+(size&1);
            if(size<0||next>end)throw formatError();
            if(kind==0x20746d66){
                if(size<16||wav.getShort()!=1)throw formatError();
                channels=wav.getShort();
                rate=wav.getInt();
                wav.getInt();
                if(wav.getShort()!=channels*2||wav.getShort()!=16)throw formatError();
            }else if(kind==0x61746164&&start<0){
                start=offset;
                length=size;
            }
            wav.position((int)next);
        }
        if(channels<1||channels>2||rate<8000||rate>96000||start<0||length%(channels*2)!=0)throw formatError();
        int frames=length/(channels*2);
        if(frames<rate||frames>rate*30)throw new IOException("Choose a clip between 1 and 30 seconds.");
        wav.position(start);
        float[] samples=new float[frames];
        for(int i=0;i<frames;i++){
            int sum=wav.getShort();
            if(channels==2)sum+=wav.getShort();
            samples[i]=sum/(32768f*channels);
        }
        return new WaveData(samples,rate);
    }
    private static IOException formatError(){return new IOException("Choose a mono or stereo 16-bit PCM WAV.");}
}
