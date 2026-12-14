package local.marinara.standalone;

import android.content.*;
import com.k2fsa.sherpa.onnx.*;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.json.*;

final class PocketTts {
    private static final String MODEL="sherpa-onnx-pocket-tts-int8-2026-01-26";
    private static final String URL_MODEL="https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"+MODEL+".tar.bz2";
    private static final String HASH="f4da7c7bd465f7b91e89191487fe90504396a51d6f0bcf94d0787633e2657293";
    private static final long SIZE=98337865;
    private static final int PORT=18767;
    private static final Set<String> FILES=new HashSet<>(Arrays.asList("lm_flow.int8.onnx","lm_main.int8.onnx",
        "encoder.onnx","decoder.int8.onnx","text_conditioner.onnx","vocab.json","token_scores.json","test_wavs/loona.wav","LICENSE"));
    private static final ExecutorService installer=Executors.newSingleThreadExecutor();
    private static PocketTts current;
    private final Context context;
    private final File root;
    private final SharedPreferences prefs;
    private ServerSocket listener;
    private OfflineTts engine;
    private WaveData reference;
    final PocketVoices voices;
    private long lastRequest;
    private volatile boolean enabled,installing;
    private volatile String status="Ready to download.";
    private final String credential;

    static synchronized PocketTts get(Context context){
        if(current==null)current=new PocketTts(context.getApplicationContext());
        return current;
    }
    private PocketTts(Context context){
        this.context=context;
        voices=new PocketVoices(context);
        root=new File(context.getNoBackupFilesDir(),MODEL);
        prefs=context.getSharedPreferences("pocket_voice",Context.MODE_PRIVATE);
        String stored=prefs.getString("credential","");
        if(!stored.matches("[a-f0-9]{48}")){
            byte[] random=new byte[24];
            new java.security.SecureRandom().nextBytes(random);
            stored=hex(random);
            prefs.edit().putString("credential",stored).apply();
        }
        credential=stored;
    }
    String address(){return "http://127.0.0.1:"+PORT+"/"+credential;}
    boolean installed(){
        for(String name:FILES)if(!new File(root,name).isFile())return false;
        return true;
    }
    boolean enabled(){return enabled;}
    boolean installing(){return installing;}
    String describe(){return installing?status:enabled?"Running on this device.":installed()?"Installed. "+status:status;}
    void resume(){
        if(installed()&&prefs.getBoolean("enabled",false)){
            try{enable();}
            catch(IOException error){status="Local port unavailable. Try enabling again.";}
        }
    }
    synchronized void enable() throws IOException{
        if(enabled)return;
        if(!installed())throw new IOException("Download the model first.");
        if(listener!=null)throw new IOException("Wait for the previous voice request to finish.");
        ServerSocket socket=new ServerSocket();
        try{
            socket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),PORT),4);
            socket.setSoTimeout(1000);
        }catch(IOException error){socket.close();throw error;}
        listener=socket;
        enabled=true;
        prefs.edit().putBoolean("enabled",true).apply();
        new Thread(()->serve(socket),"pocket-tts").start();
    }
    synchronized void disable(){
        prefs.edit().putBoolean("enabled",false).apply();
        stop();
    }
    synchronized void stop(){
        enabled=false;
        if(listener!=null)try{listener.close();}catch(IOException ignored){}
    }
    synchronized void install(Runnable finished){
        if(installing||installed()){finished.run();return;}
        installing=true;
        installer.execute(()->{
            try{download();status="Model installed.";}
            catch(Exception error){status="Download failed. "+error.getMessage();}
            finally{installing=false;finished.run();}
        });
    }
    private void download() throws Exception{
        File parent=root.getParentFile();
        if(parent.getUsableSpace()<335544320)throw new IOException("Allow at least 320 MiB of free space.");
        File archive=new File(parent,MODEL+".part"), staging=new File(parent,MODEL+".install");
        Engine.remove(staging);Files.deleteIfExists(archive.toPath());
        try{
            long count=0;
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            HttpsURLConnection connection=(HttpsURLConnection)new URL(URL_MODEL).openConnection();
            connection.setConnectTimeout(15000);connection.setReadTimeout(30000);
            try(InputStream in=connection.getInputStream();OutputStream out=new BufferedOutputStream(new FileOutputStream(archive))){
                byte[] buffer=new byte[131072];int n;
                while((n=in.read(buffer))!=-1){
                    count+=n;
                    if(count>SIZE)throw new IOException("Unexpected model size.");
                    digest.update(buffer,0,n);out.write(buffer,0,n);
                    status="Downloading model "+count*100/SIZE+"%";
                }
            }finally{connection.disconnect();}
            if(count!=SIZE||!HASH.equals(hex(digest.digest())))throw new IOException("Model checksum mismatch.");
            status="Installing model…";
            if(!staging.mkdir())throw new IOException("Cannot create model folder.");
            Set<String> found=new HashSet<>();
            try(TarArchiveInputStream tar=new TarArchiveInputStream(new BZip2CompressorInputStream(
                    new BufferedInputStream(new FileInputStream(archive))))){
                TarArchiveEntry entry;
                String prefix=MODEL+"/";
                while((entry=tar.getNextEntry())!=null){
                    if(!entry.getName().startsWith(prefix))continue;
                    String name=entry.getName().substring(prefix.length());
                    if(!FILES.contains(name))continue;
                    if(!entry.isFile()||entry.isLink()||entry.isSymbolicLink()||!found.add(name))throw new IOException("Unexpected model file.");
                    File dest=new File(staging,name);
                    Files.createDirectories(dest.getParentFile().toPath());
                    try(OutputStream out=new FileOutputStream(dest)){
                        byte[] buffer=new byte[131072];int n;
                        while((n=tar.read(buffer))!=-1)out.write(buffer,0,n);
                    }
                }
            }
            if(!found.equals(FILES))throw new IOException("Missing model files.");
            if(root.exists())Engine.remove(root);
            Files.move(staging.toPath(),root.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(archive.toPath());Engine.remove(staging);}
    }
    private static String hex(byte[] bytes){
        char[] digits="0123456789abcdef".toCharArray(),out=new char[bytes.length*2];
        for(int i=0;i<bytes.length;i++){out[i*2]=digits[(bytes[i]&255)>>>4];out[i*2+1]=digits[bytes[i]&15];}
        return new String(out);
    }
    private void serve(ServerSocket socket){
        try{
            while(!socket.isClosed()){
                try(Socket client=socket.accept()){
                    client.setSoTimeout(3000);
                    handle(client);
                }catch(SocketTimeoutException ignored){}
                catch(IOException ignored){}
                if(engine!=null&&android.os.SystemClock.elapsedRealtime()-lastRequest>120000)unload();
            }
        }finally{
            unload();
            synchronized(this){listener=null;enabled=false;}
        }
    }
    private static String line(InputStream in) throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(int c;(c=in.read())!=-1;){
            if(c==10)return out.toString("US-ASCII").trim();
            if(out.size()==8192)throw new IOException("Line too long");
            out.write(c);
        }
        throw new EOFException();
    }
    private void handle(Socket socket)throws IOException{
        InputStream in=new BufferedInputStream(socket.getInputStream());
        OutputStream out=new BufferedOutputStream(socket.getOutputStream());
        String[] request=line(in).split(" ");
        if(request.length!=3)return;
        Map<String,String> headers=new HashMap<>();
        for(int n=0;;n++){
            if(n>=40)return;
            String header=line(in);
            if(header.isEmpty())break;
            int i=header.indexOf(':');
            if(i<=0)return;
            String key=header.substring(0,i).toLowerCase(Locale.ROOT);
            if(headers.put(key,header.substring(i+1).trim())!=null)return;
        }
        String prefix="/"+credential+"/";
        if(!request[1].startsWith(prefix)||headers.containsKey("origin")){
            json(out,404,"{\"error\":\"Not found\"}");return;
        }
        String path=request[1].substring(prefix.length());
        if("GET".equals(request[0])&&"openapi.json".equals(path)){json(out,200,"{\"paths\":{}}");return;}
        if("GET".equals(request[0])&&"v1/voices".equals(path)){
            try{
                JSONArray options=new JSONArray().put(new JSONObject().put("id","loona").put("name","Loona (built in)"));
                for(Map.Entry<String,String> voice:voices.list().entrySet())
                    options.put(new JSONObject().put("id",voice.getKey()).put("name",voice.getValue()));
                json(out,200,new JSONObject().put("voices",options).toString());
            }catch(JSONException error){json(out,503,"{\"error\":\"Could not list voices\"}");}
            return;
        }
        if(!"POST".equals(request[0])||!"v1/audio/speech".equals(path)){json(out,404,"{\"error\":\"Not found\"}");return;}
        if(headers.containsKey("transfer-encoding")){json(out,400,"{\"error\":\"Content length required\"}");return;}
        try{
            int size=Integer.parseInt(headers.getOrDefault("content-length","0"));
            if(size<1||size>32768)throw new IllegalArgumentException();
            byte[] bytes=new byte[size];
            new DataInputStream(in).readFully(bytes);
            JSONObject input=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
            String text=input.getString("input").trim();
            if(text.isEmpty()||text.length()>2000)throw new IllegalArgumentException();
            String voice=input.optString("voice","loona");
            boolean builtin="loona".equalsIgnoreCase(voice)||"alba".equalsIgnoreCase(voice);
            WaveData selected=builtin?null:voices.load(voice);
            if(!builtin&&selected==null){
                json(out,400,"{\"error\":\"Voice unavailable. Refresh voices in Marinara.\"}");return;
            }
            double speed=input.optDouble("speed",1);
            byte[] audio=synthesize(text,(float)(Double.isFinite(speed)?Math.max(0.5,Math.min(2,speed)):1),selected);
            response(out,200,"audio/wav",audio);
        }catch(IllegalArgumentException|JSONException error){
            json(out,400,"{\"error\":\"Send 1 to 2000 characters of text\"}");
        }catch(Exception|LinkageError error){
            android.util.Log.e("Pastina","Pocket TTS synthesis failed ("+error.getClass().getSimpleName()+")");
            json(out,503,"{\"error\":\"Local Pocket TTS could not synthesize audio\"}");
        }
    }
    private byte[] synthesize(String text,float speed,WaveData selected)throws IOException{
        try{
            if(engine==null){
                OfflineTtsPocketModelConfig pocket=new OfflineTtsPocketModelConfig();
                pocket.setLmFlow(file("lm_flow.int8.onnx"));pocket.setLmMain(file("lm_main.int8.onnx"));
                pocket.setEncoder(file("encoder.onnx"));pocket.setDecoder(file("decoder.int8.onnx"));
                pocket.setTextConditioner(file("text_conditioner.onnx"));pocket.setVocabJson(file("vocab.json"));
                pocket.setTokenScoresJson(file("token_scores.json"));pocket.setVoiceEmbeddingCacheCapacity(2);
                OfflineTtsModelConfig model=new OfflineTtsModelConfig();
                model.setPocket(pocket);model.setNumThreads(4);
                OfflineTtsConfig config=new OfflineTtsConfig();config.setModel(model);config.setMaxNumSentences(10);
                engine=new OfflineTts(null,config);
                reference=WaveReader.Companion.readWave(file("test_wavs/loona.wav"));
            }
            GenerationConfig settings=new GenerationConfig();
            WaveData sample=selected==null?reference:selected;
            settings.setReferenceAudio(sample.getSamples());settings.setReferenceSampleRate(sample.getSampleRate());
            settings.setSpeed(speed);
            GeneratedAudio audio=engine.generateWithConfig(text,settings);
            return wav(audio.getSamples(),audio.getSampleRate());
        }finally{lastRequest=android.os.SystemClock.elapsedRealtime();}
    }
    private String file(String name){return new File(root,name).getAbsolutePath();}
    private void unload(){
        if(engine!=null){engine.free();engine=null;reference=null;}
    }
    static byte[] wav(float[] samples,int rate)throws IOException{
        if(samples.length==0||samples.length>6_000_000||rate<=0||rate>192000)throw new IOException("Invalid audio");
        int length=samples.length*2;
        ByteBuffer out=ByteBuffer.allocate(44+length).order(ByteOrder.LITTLE_ENDIAN);
        out.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36+length);
        out.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short)1).putShort((short)1);
        out.putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16);
        out.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(length);
        for(float sample:samples)out.putShort((short)Math.round(32767*Math.max(-1,Math.min(1,sample))));
        return out.array();
    }
    private static void json(OutputStream out,int code,String body)throws IOException{
        response(out,code,"application/json",body.getBytes(StandardCharsets.UTF_8));
    }
    private static void response(OutputStream out,int code,String type,byte[] body)throws IOException{
        String reason=code==200?"OK":code==400?"Bad Request":code==404?"Not Found":"Service Unavailable";
        out.write(("HTTP/1.1 "+code+" "+reason+"\r\nContent-Type: "+type+"\r\nContent-Length: "+body.length+
            "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.write(body);out.flush();
    }
}
