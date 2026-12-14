package local.marinara.standalone;
import android.content.*;
import android.os.*;
import android.speech.*;
import android.webkit.*;
import android.media.projection.MediaProjectionManager;
import java.util.*;
import org.json.JSONObject;

final class Bridge {
    final Main owner;
    volatile String key="";
    int callState;
    String callToken;
    boolean backgroundCall(){return CallService.call==this && CallService.running;}
    void stopCall(){
        if(CallService.call!=this)return;
        if(owner.web!=null&&owner.local(owner.web.getUrl()))
            owner.web.evaluateJavascript("window.__pastinaContinueCall?.(false)",null);
        CallService.call=null;
        CallService.running=false;
        owner.stopService(new Intent(owner,CallService.class));
        if(owner.web!=null&&owner.web.getWindowVisibility()!=android.view.View.VISIBLE)
            owner.web.dispatchWindowVisibilityChanged(owner.web.getWindowVisibility());
    }
    void callAction(String action){
        if(!backgroundCall()||owner.web==null||!owner.local(owner.web.getUrl()))return;
        owner.web.evaluateJavascript("window.__pastinaCallAction?.("+JSONObject.quote(action)+")",null);
    }
    String callName="",callPhase="";
    android.graphics.Bitmap callIcon;
    long callStarted;
    void prepareBackgroundCall(){
        if(callState==0||CallService.call==this||!owner.access.enabled(1)||!owner.access.enabled(3)
            ||!owner.access.prefs.getBoolean("continueCalls",false))return;
        callToken=UUID.randomUUID().toString();
        CallService.call=this;
        try{owner.startForegroundService(new Intent(owner,CallService.class));}
        catch(IllegalStateException | SecurityException e){stopCall();}
    }
    @JavascriptInterface public void callState(String k,int state,String name,String avatar,String phase){
        if(phase==null||phase.length()>24||state<0||state>3||name==null||name.length()>120||avatar==null||avatar.length()>32000)return;
        run(k,()->{
            if(state==0){callState=0;callName="";callIcon=null;stopCall();return;}
            if(callState==0)callStarted=System.currentTimeMillis();
            boolean changed=callState!=state||!callName.equals(name)||!callPhase.equals(phase);
            callPhase=phase;
            callState=state;
            callName=name;
            if(!avatar.isEmpty()){
                try{
                    byte[] bytes=android.util.Base64.decode(avatar,android.util.Base64.DEFAULT);
                    android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();
                    bounds.inJustDecodeBounds=true;
                    android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
                    if(bounds.outWidth==64&&bounds.outHeight==64)
                        callIcon=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                }catch(IllegalArgumentException ignored){}
                changed=true;
            }
            if(changed&&backgroundCall())owner.startService(new Intent(owner,CallService.class));
        });
    }
    static final ArrayDeque<String> vad=new ArrayDeque<>();
    @JavascriptInterface public void vadReport(String k,String line){
        if(line==null||line.length()>320)return;
        run(k,()->{
            if(!backgroundCall()||!owner.access.prefs.getBoolean("vad",false))return;
            if(vad.size()>=120)vad.removeFirst();
            vad.addLast(line);
        });
    }
    SpeechRecognizer voice;
    SpeechSession session;
    static String dictationStatus="No browser dictation attempt recorded. Try Browser speech recognition in Calls.";
    static void dictation(String status){dictationStatus=java.text.DateFormat.getTimeInstance().format(new Date())+"  "+status;}
    final String script;
    boolean asking;
    Bridge(Main a){
        owner=a;
        try(java.io.InputStream in=a.getAssets().open("bridge.js")){
            byte[] bytes=new byte[in.available()];new java.io.DataInputStream(in).readFully(bytes);
            script=new String(bytes,"UTF-8");
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    boolean valid(String k){return k!=null && !k.isEmpty() && k.equals(key);}
    void inject(String url){
        if(!owner.local(url)||!owner.local(owner.web.getUrl()))return;
        String path=android.net.Uri.parse(url).getPath();
        if(path==null||path.startsWith("/api/")||path.startsWith("/uploads/"))return;
        if(key.isEmpty())key=UUID.randomUUID().toString();
        owner.web.evaluateJavascript(script+"("+JSONObject.quote(key)+","+JSONObject.quote(Engine.origin)+")",null);
    }
    @JavascriptInterface public void navigationColor(String k,int rgb){
        run(k,()->{
            owner.webBarColor=0xff000000|(rgb&0xffffff);
            owner.refreshNavigationBar();
        });
    }
    void run(String k,Runnable task){
        if(valid(k))owner.runOnUiThread(()->{if(valid(k)&&!owner.isDestroyed()&&owner.web!=null&&owner.local(owner.web.getUrl()))task.run();});
    }
    @JavascriptInterface public String permission(String k){return valid(k)?owner.access.permission():"denied";}
    @JavascriptInterface public void request(String k){
        run(k,()->{if(owner.access.enabled(3))owner.access.sync();else if(owner.hasWindowFocus())owner.access.ask(3);});
    }
    @JavascriptInterface public void autonomousResult(String k,String chat,boolean success){
        run(k,()->{
            if(!success){
                owner.access.toastMessage("Could not confirm change. Check chat settings.");
                return;
            }
            String tag=MessageActions.PREFIX+chat;
            ReplyAlerts.Reply event=owner.access.replies.latest.get(tag);
            String name=event==null||event.name==null||event.name.trim().isEmpty()?"this chat":event.name;
            owner.access.toastMessage("Autonomous messages disabled for "+name);
            owner.access.manager.cancel(tag,1);
        });
    }
    @JavascriptInterface public void generationResult(String k,String id,boolean reply,String chat,String error){
        run(k,()->owner.access.replies.actions.finish(id,reply,chat,error));
    }
    @JavascriptInterface public void callModelIssue(String k){
        run(k,()->new android.app.AlertDialog.Builder(owner)
            .setTitle("Marinara Calls has no model")
            .setMessage("Marinara returned no reply for this call. This can happen when the chat uses “Main” instead of a specific model connection. In the chat settings, select a specific model connection, then try the call again.")
            .setPositiveButton("OK",null)
            .show());
    }
    @JavascriptInterface public void replyPreferences(String k,boolean conversation,boolean generation){
        run(k,()->owner.access.prefs.edit().putBoolean("conversationMobile",conversation)
            .putBoolean("generationMobile",generation).apply());
    }
    @JavascriptInterface public void post(String k,String title,String tag){run(k,()->owner.access.replies.fromWeb(title,tag));}
    @JavascriptInterface public void save(String k,String type,String filename){
        run(k,()->{
            if(owner.download!=null||!owner.hasWindowFocus()){owner.web.evaluateJavascript("delete window.__localData",null);return;}
            owner.download="native";
            String safe=filename.replaceAll("[\\\\/\\p{Cntrl}]","_");
            String mime=type.matches("[a-zA-Z0-9.+-]+/[a-zA-Z0-9.+-]+")?type:"application/octet-stream";
            owner.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mime).putExtra(Intent.EXTRA_TITLE,safe),2);
        });
    }
    @JavascriptInterface public void speech(String k,String action,String lang){
        run(k,()->{
            if("stop".equals(action)){
                if(session!=null)session.requestStop();
                return;
            }
            if("abort".equals(action)){finish("","aborted");return;}
            dictation("Request received. Checking microphone and recognition service.");
            if(!owner.access.enabled(1)||(!owner.hasWindowFocus()&&!backgroundCall())){
                owner.access.toastMessage("Enable Microphone in the utility dock first.");finish("","not-allowed");return;
            }
            if(!SpeechRecognizer.isRecognitionAvailable(owner)){finish("","service-not-allowed");return;}
            stopSpeech();
            try{
                voice=SpeechRecognizer.createSpeechRecognizer(owner);
                session=new SpeechSession(voice);
                voice.setRecognitionListener(session);
                session.watch("Starting Android recognition service",10000);
                voice.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE,lang)
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true));
            }catch(Exception e){finish("","audio-capture");}
        });
    }
    void stopSpeech(){
        if(session!=null){session.timer.removeCallbacksAndMessages(null);session=null;}
        if(voice!=null){SpeechRecognizer v=voice;voice=null;v.destroy();}
    }
    void finish(String text,String error){
        if(session!=null)dictation(session.summary(text.isEmpty()?error:"Transcript delivered"));
        else if(!error.isEmpty())dictation(error);
        stopSpeech();
        if("no-speech".equals(error))owner.access.toastMessage("Android returned no transcript. See Developer tools → Diagnostics → Browser dictation.");
        if(!error.isEmpty()&&!"aborted".equals(error))android.util.Log.w("Pastina", "Dictation failed: "+error);
        if(!key.isEmpty()&&owner.web!=null)owner.web.evaluateJavascript("window.__speechDone?.("+JSONObject.quote(text)+","+JSONObject.quote(error)+")",null);
    }
    final class SpeechSession implements RecognitionListener {
        final SpeechRecognizer recognizer;
        final Handler timer=new Handler(Looper.getMainLooper());
        boolean ready,heard,stopRequested,stopping,partial;
        float peak=Float.NEGATIVE_INFINITY;
        int errorCode;
        boolean speaking;
        float ambient=Float.NaN;
        long lastLevel;
        String summary(String state){
            return state+"\nMicrophone ready: "+ready+"\nSpeech detected: "+heard+
                "\nPeak level: "+(Float.isFinite(peak)?String.format(Locale.ROOT,"%.1f dB",peak):"unreported")+
                "\nPartial transcript received: "+partial+(errorCode==0?"":"\nAndroid recognition error: "+errorCode);
        }
        void watch(String state,int duration){
            dictation(summary(state));
            timer.removeCallbacksAndMessages(null);
            timer.postDelayed(()->{
                if(voice==recognizer)finish("",ready?"network":"audio-capture");
            },duration);
        }
        void requestStop(){
            stopRequested=true;
            if(!ready||stopping)return;
            stopping=true;
            watch("Waiting for final transcript",12000);
            try{recognizer.stopListening();}
            catch(RuntimeException e){finish("","audio-capture");}
        }
        SpeechSession(SpeechRecognizer recognizer){this.recognizer=recognizer;}
        void event(String name){
            if(voice==recognizer&&!key.isEmpty()&&owner.web!=null)
                owner.web.evaluateJavascript("window.__speechEvent?.("+JSONObject.quote(name)+")",null);
        }
        public void onResults(Bundle bundle){
            if(voice!=recognizer)return;
            ArrayList<String> results=bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if(results!=null)for(String text:results){
                if(text!=null&&!text.trim().isEmpty()){finish(text,"");return;}
            }
            finish("","no-speech");
        }
        public void onError(int code){
            if(voice!=recognizer)return;
            errorCode=code;
            String error;
            switch(code){
                case 1:case 2:case 4:case 11:error="network";break;
                case 6:case 7:error="no-speech";break;
                case 9:error="not-allowed";break;
                case 12:case 13:error="language-not-supported";break;
                default:error="audio-capture";
            }
            finish("",error);
        }
        public void onReadyForSpeech(Bundle bundle){
            if(voice!=recognizer)return;
            ready=true;timer.removeCallbacksAndMessages(null);
            dictation(summary("Listening"));
            event("start");
            if(stopRequested)requestStop();
        }
        public void onBeginningOfSpeech(){
            if(voice!=recognizer)return;
            speaking=true;heard=true;dictation(summary("Speech detected"));event("speechstart");
        }
        public void onEndOfSpeech(){speaking=false;event("speechend");}
        public void onRmsChanged(float value){
            if(voice!=recognizer||!Float.isFinite(value))return;
            peak=Math.max(peak,value);
            if(!speaking){
                ambient=Float.isNaN(ambient)?value:Math.min(ambient+0.15f,value);
                return;
            }
            long now=SystemClock.elapsedRealtime();
            if(now-lastLevel>=100&&(Float.isNaN(ambient)||value>=ambient+2f)){
                lastLevel=now;
                event("soundlevel");
            }
        }
        public void onBufferReceived(byte[] bytes){}
        public void onPartialResults(Bundle bundle){
            if(voice!=recognizer)return;
            ArrayList<String> results=bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if(results!=null)for(String result:results)if(result!=null&&!result.trim().isEmpty())partial=true;
        }
        public void onEvent(int type,Bundle bundle){}
    }
    @JavascriptInterface public void share(String k,boolean start){
        run(k,()->{
            if(!start){stopShare();return;}
            if(asking||!owner.hasWindowFocus()||!owner.access.enabled(4)){
                owner.access.toastMessage("Enable Screen sharing in the utility dock first.");ended();return;
            }
            asking=true;
            owner.startActivityForResult(owner.getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),8);
        });
    }
    void screenResult(int result,Intent data){
        if(!asking||result!=-1||data==null||key.isEmpty()||!owner.access.enabled(4)){asking=false;ended();return;}
        asking=false;Screen.target=this;
        owner.startForegroundService(new Intent(owner,Screen.class).putExtra("consent",data));
    }
    void ended(){if(!key.isEmpty())owner.web.evaluateJavascript("window.__screenEnd?.()",null);}
    void stopShare(){asking=false;if(Screen.target==this)owner.stopService(new Intent(owner,Screen.class));}
    void invalidate(){stopCall();callState=0;callName="";callIcon=null;key="";stopSpeech();stopShare();}
}
