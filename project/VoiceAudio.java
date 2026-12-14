package local.marinara.standalone;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.os.SystemClock;
import com.k2fsa.sherpa.onnx.WaveData;
import java.io.*;
import java.nio.*;
import java.util.Arrays;

final class VoiceAudio {
    private static final int MAX_SECONDS=30;
    static WaveData read(Context context,Uri uri)throws IOException{
        try(InputStream raw=context.getContentResolver().openInputStream(uri)){
            if(raw==null)throw new IOException("Could not open the file.");
            BufferedInputStream in=new BufferedInputStream(raw);
            in.mark(12);
            byte[] header=new byte[12];
            int count=0;
            while(count<header.length){
                int n=in.read(header,count,header.length-count);
                if(n<0)break;
                count+=n;
            }
            in.reset();
            if(count==12&&header[0]=='R'&&header[1]=='I'&&header[2]=='F'&&header[3]=='F'&&
                    header[8]=='W'&&header[9]=='A'&&header[10]=='V'&&header[11]=='E')return PocketVoices.decode(in);
        }
        return decodeMedia(context,uri);
    }
    private static WaveData decodeMedia(Context context,Uri uri)throws IOException{
        MediaExtractor extractor=new MediaExtractor();
        MediaCodec decoder=null;
        boolean started=false;
        try{
            extractor.setDataSource(context,uri,null);
            MediaFormat input=null;
            String mime=null;
            for(int i=0;i<extractor.getTrackCount();i++){
                MediaFormat candidate=extractor.getTrackFormat(i);
                String type=candidate.getString(MediaFormat.KEY_MIME);
                if(type!=null&&type.startsWith("audio/")){
                    input=candidate;mime=type;extractor.selectTrack(i);break;
                }
            }
            if(input==null)throw new IOException("This file has no audio track.");
            decoder=MediaCodec.createDecoderByType(mime);
            decoder.configure(input,null,null,0);
            decoder.start();started=true;
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            int rate=0,channels=0,total=0,encoding=AudioFormat.ENCODING_PCM_16BIT;
            float[] samples=null;
            boolean inputEnded=false,outputEnded=false;
            long deadline=SystemClock.elapsedRealtime()+30000;
            while(!outputEnded){
                if(SystemClock.elapsedRealtime()>deadline)throw new IOException("Audio conversion timed out.");
                if(!inputEnded){
                    int slot=decoder.dequeueInputBuffer(5000);
                    if(slot>=0){
                        ByteBuffer buffer=decoder.getInputBuffer(slot);
                        if(buffer==null)throw new IOException("Audio decoder refused the input.");
                        buffer.clear();
                        int size=extractor.readSampleData(buffer,0);
                        if(size<0){
                            decoder.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEnded=true;
                        }else{
                            decoder.queueInputBuffer(slot,0,size,extractor.getSampleTime(),0);
                            extractor.advance();
                        }
                    }
                }
                int slot=decoder.dequeueOutputBuffer(info,5000);
                if(slot==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat format=decoder.getOutputFormat();
                    int updatedRate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    int updatedChannels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if(updatedRate<8000||updatedRate>96000||updatedChannels<1||updatedChannels>8||
                            (total>0&&updatedRate!=rate))throw new IOException("Unsupported audio format.");
                    rate=updatedRate;channels=updatedChannels;
                    encoding=format.containsKey(MediaFormat.KEY_PCM_ENCODING)?format.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
                    if(encoding!=AudioFormat.ENCODING_PCM_16BIT&&encoding!=AudioFormat.ENCODING_PCM_FLOAT)
                        throw new IOException("Unsupported audio sample format.");
                    if(samples==null)samples=new float[rate*MAX_SECONDS];
                }else if(slot>=0){
                    try{
                        if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                            if(samples==null)throw new IOException("Decoder returned no audio format.");
                            ByteBuffer buffer=decoder.getOutputBuffer(slot);
                            if(buffer==null)throw new IOException("Decoder returned no audio buffer.");
                            buffer.position(info.offset).limit(info.offset+info.size);
                            buffer.order(ByteOrder.LITTLE_ENDIAN);
                            boolean floats=encoding==AudioFormat.ENCODING_PCM_FLOAT;
                            int frame=channels*(floats?4:2);
                            while(buffer.remaining()>=frame&&total<samples.length){
                                float sum=0;
                                for(int c=0;c<channels;c++){
                                    float value=floats?buffer.getFloat():buffer.getShort()/32768f;
                                    sum+=Float.isFinite(value)?Math.max(-1,Math.min(1,value)):0;
                                }
                                samples[total++]=sum/channels;
                            }
                        }
                        outputEnded=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0||samples!=null&&total==samples.length;
                    }finally{decoder.releaseOutputBuffer(slot,false);}
                }
            }
            if(samples==null||total<rate)throw new IOException("The audio track must be at least one second.");
            return new WaveData(Arrays.copyOf(samples,total),rate);
        }catch(RuntimeException failure){
            throw new IOException("Android could not decode this audio track.",failure);
        }finally{
            if(decoder!=null){
                try{if(started)decoder.stop();}catch(RuntimeException ignored){}
                decoder.release();
            }
            extractor.release();
        }
    }
}
