package local.marinara.standalone;

import android.app.AlertDialog;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.widget.EditText;
import com.k2fsa.sherpa.onnx.WaveData;
import java.io.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

final class VoiceMenu {
    private static final int RATE=16000;
    private static final int SECONDS=15;
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Main host;
    private final PocketTts pocket;
    private Recording recording;

    VoiceMenu(Main host){this.host=host;pocket=PocketTts.get(host);}
    void microphone(){
        String mic=host.access.enabled(1)?"Microphone · On":"Microphone · Off";
        new ShellMenu(host).setTitle("Microphone").setItems(new String[]{mic,"Continue call when switching apps · "+(host.access.prefs.getBoolean("continueCalls",false)?"On":"Off"),"Local Pocket TTS  ›"},(d,i)->{
            if(i==0)host.access.ask(1);else if(i==1)callPreference();else pocket();
        }).setNegativeButton("Close",null).show();
    }
    private void callPreference(){
        boolean enabled=host.access.prefs.getBoolean("continueCalls",false);
        android.widget.CheckBox automatic=new android.widget.CheckBox(host);
        automatic.setText("Unmute on the first switch unless I muted myself");
        automatic.setChecked(host.access.prefs.getBoolean("firstUnmute",false));
        new ShellMenu(host).setTitle("Continue call when switching apps").setView(automatic)
            .setNeutralButton("Save preference",(d,w)->{
                host.access.prefs.edit().putBoolean("firstUnmute",automatic.isChecked()).apply();
                microphone();
            })
            .setMessage("Keep an active call going when you switch apps. A notification lets you mute or hang up. Requires microphone and notification access.")
            .setPositiveButton(enabled?"Turn off":"Turn on",(dialog,button)->{
                host.access.prefs.edit().putBoolean("continueCalls",!enabled).putBoolean("firstUnmute",automatic.isChecked()).apply();
                if(enabled&&host.bridge!=null)host.bridge.stopCall();
                microphone();
            }).setNegativeButton("Back",(dialog,button)->microphone()).show();
    }
    void pocket(){
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        if(pocket.enabled()){
            add(labels,actions,"Copy server address",this::copyAddress);
            add(labels,actions,"Disable local server",()->{pocket.disable();pocket();});
        }else if(pocket.installed())add(labels,actions,"Enable local server",()->{
            try{pocket.enable();pocket();}catch(IOException error){notice(error.getMessage());}
        });
        else if(!pocket.installing())add(labels,actions,"Download model · 98 MB",()->{
            pocket.install(()->host.runOnUiThread(()->{if(alive())notice(pocket.describe());}));
            pocket();
        });
        add(labels,actions,"Import voice · WAV, MP3 or MP4",this::pick);
        add(labels,actions,"Record voice",this::record);
        add(labels,actions,"Manage voices  ›",this::manage);
        android.widget.ListView list=new android.widget.ListView(host);
        android.widget.TextView status=new android.widget.TextView(host);
        status.setText(pocket.describe());
        int padding=Math.round(24*host.getResources().getDisplayMetrics().density);
        status.setPadding(padding,padding/2,padding,padding/2);
        list.addHeaderView(status,null,false);
        list.setAdapter(new android.widget.ArrayAdapter<>(host,android.R.layout.simple_list_item_1,labels));
        AlertDialog dialog=new ShellMenu(host).setTitle("Local Pocket TTS").setView(list)
            .setNegativeButton("Back",(d,w)->microphone()).create();
        list.setOnItemClickListener((parent,view,index,id)->{
            if(index<1)return;
            dialog.dismiss();actions.get(index-1).run();
        });
        dialog.show();
    }
    private void add(List<String> labels,List<Runnable> actions,String title,Runnable task){
        labels.add(title);actions.add(task);
    }
    private void copyAddress(){
        host.getSystemService(android.content.ClipboardManager.class)
            .setPrimaryClip(ClipData.newPlainText("Pocket TTS server address",pocket.address()));
        notice("Pocket TTS address copied.");
    }
    private boolean alive(){return !host.isFinishing()&&!host.isDestroyed();}
    private void notice(String text){host.access.toastMessage(text);}
    private void pick(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/mp4","application/mp4"});
        try{host.startActivityForResult(intent,18);}catch(ActivityNotFoundException error){notice("No file picker available.");}
    }
    void imported(Uri uri){
        io.execute(()->{
            try{
                WaveData audio=VoiceAudio.read(host,uri);
                host.runOnUiThread(()->{if(alive())name("Add voice","",value->pocket.voices.add(value,audio));});
            }catch(IOException|SecurityException error){
                host.runOnUiThread(()->{if(alive())notice(error.getMessage());});
            }
        });
    }
    private void manage(){
        Map<String,String> options=new LinkedHashMap<>();
        options.put("loona","Loona (built in)");
        options.putAll(pocket.voices.list());
        List<String> ids=new ArrayList<>(options.keySet());
        new ShellMenu(host).setTitle("Pocket TTS voices")
            .setItems(options.values().toArray(new String[0]),(d,i)->manageVoice(ids.get(i),options.get(ids.get(i))))
            .setNegativeButton("Back",(d,w)->pocket()).show();
    }
    private void manageVoice(String id,String label){
        if("loona".equals(id)){
            new ShellMenu(host).setTitle(label).setMessage("Built-in voice ID: loona")
                .setNegativeButton("Back",(d,w)->manage()).show();
            return;
        }
        new ShellMenu(host).setTitle(label).setItems(new String[]{"Rename","Copy voice ID","Delete"},(d,i)->{
            if(i==0)name("Rename voice",label,value->pocket.voices.rename(id,value));
            else if(i==1){
                host.getSystemService(android.content.ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("Pocket TTS voice ID",id));
                notice("Voice ID copied.");
            }else new ShellMenu(host).setTitle("Delete "+label+"?")
                .setMessage("Choose a replacement in Marinara for any character using this voice.")
                .setNegativeButton("Cancel",(a,b)->manage())
                .setPositiveButton("Delete",(a,b)->write(()->pocket.voices.delete(id))).show();
        }).setNegativeButton("Back",(d,w)->manage()).show();
    }
    interface NamedAction{void run(String value)throws IOException;}
    interface VoiceAction{void run()throws IOException;}
    private void name(String title,String current,NamedAction action){
        EditText input=new EditText(host);
        input.setSingleLine(true);input.setHint("Voice name");input.setText(current);input.selectAll();
        AlertDialog dialog=new ShellMenu(host).setTitle(title).setView(input)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view->{
            String value=input.getText().toString().trim();
            try{PocketVoices.validateName(value);}
            catch(IOException error){input.setError(error.getMessage());return;}
            dialog.dismiss();
            write(()->action.run(value));
        });
    }
    private void write(VoiceAction action){
        io.execute(()->{
            try{
                action.run();
                host.runOnUiThread(()->{if(alive()){notice("Refresh the voice list in Marinara.");manage();}});
            }catch(IOException error){host.runOnUiThread(()->{if(alive())notice(error.getMessage());});}
        });
    }
    private void record(){
        if(!host.access.enabled(1)){
            notice("Enable Microphone first.");
            host.access.ask(1);
            return;
        }
        if(recording!=null){notice("A recording is already in progress.");return;}
        if(host.bridge!=null&&host.bridge.voice!=null){notice("Stop dictation before recording a voice.");return;}
        Recording attempt=new Recording();
        recording=attempt;
        attempt.dialog=new ShellMenu(host).setTitle("Record voice")
            .setMessage("Tap Start when ready. You can pause or stop any time. The clip can hold up to 15 seconds.")
            .setNegativeButton("Cancel",(d,w)->attempt.cancel())
            .setNeutralButton("Start",null)
            .setPositiveButton("Stop",null).create();
        attempt.dialog.setOnCancelListener(d->attempt.cancel());
        attempt.dialog.show();
        android.widget.Button capture=attempt.dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        android.widget.Button finish=attempt.dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        finish.setEnabled(false);
        capture.setOnClickListener(view->{
            if(!attempt.started){
                attempt.started=true;
                attempt.dialog.setMessage("Recording…");
                capture.setText("Pause");
                finish.setEnabled(true);
                new Thread(attempt::capture,"pocket-voice-recording").start();
            }else{
                attempt.paused=!attempt.paused;
                attempt.dialog.setMessage(attempt.paused?"Paused":"Recording…");
                capture.setText(attempt.paused?"Resume":"Pause");
            }
        });
        finish.setOnClickListener(view->{
            attempt.stop=true;
            capture.setEnabled(false);finish.setEnabled(false);
            attempt.dialog.setMessage("Finishing recording…");
        });
    }
    void cancelRecording(){if(recording!=null)recording.cancel();}
    final class Recording {
        volatile boolean stop,cancelled,paused;
        boolean started;
        AlertDialog dialog;
        void cancel(){
            cancelled=true;stop=true;
            if(!started&&recording==this)recording=null;
            if(dialog!=null)dialog.dismiss();
        }
        void capture(){
            WaveData audio=null;
            String error=null;
            AudioRecord recorder=null;
            try{
                int buffer=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                if(buffer<=0)throw new IOException("Microphone recording is unavailable.");
                short[] pcm=new short[RATE*SECONDS];
                int total=0;
                long lastSample=SystemClock.elapsedRealtime();
                while(!stop&&total<pcm.length){
                    if(paused){
                        close(recorder);recorder=null;
                        SystemClock.sleep(30);
                        continue;
                    }
                    if(recorder==null){
                        recorder=new AudioRecord(MediaRecorder.AudioSource.MIC,RATE,AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,Math.max(buffer,4096));
                        if(recorder.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Could not open the microphone.");
                        recorder.startRecording();
                        if(recorder.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("Could not start the microphone.");
                        lastSample=SystemClock.elapsedRealtime();
                    }
                    int count=recorder.read(pcm,total,Math.min(1024,pcm.length-total),AudioRecord.READ_NON_BLOCKING);
                    if(count<0)throw new IOException("The microphone stopped responding.");
                    if(count==0){
                        if(SystemClock.elapsedRealtime()-lastSample>3000)throw new IOException("No audio received from the microphone.");
                        SystemClock.sleep(15);
                    }else if(!paused){
                        total+=count;lastSample=SystemClock.elapsedRealtime();
                    }
                }
                if(!cancelled){
                    if(total<RATE)throw new IOException("Record at least one second.");
                    float[] samples=new float[total];
                    int peak=0;
                    for(int i=0;i<total;i++){
                        peak=Math.max(peak,Math.abs((int)pcm[i]));
                        samples[i]=pcm[i]/32768f;
                    }
                    if(peak<96)throw new IOException("No audible recording. Close any active call and try again.");
                    audio=new WaveData(samples,RATE);
                }
            }catch(IOException|RuntimeException failure){error=failure.getMessage();}
            finally{
                close(recorder);
            }
            WaveData result=audio;
            String message=error;
            host.runOnUiThread(()->{
                if(recording==this)recording=null;
                if(dialog!=null)dialog.dismiss();
                if(cancelled||!alive())return;
                if(result==null)notice(message==null?"Recording failed.":message);
                else name("Save recorded voice","",value->pocket.voices.add(value,result));
            });
        }
        void close(AudioRecord recorder){
            if(recorder==null)return;
            try{if(recorder.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)recorder.stop();}
            catch(RuntimeException ignored){}
            recorder.release();
        }
    }
}
