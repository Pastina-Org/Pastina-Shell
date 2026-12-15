package local.marinara.standalone;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.net.URL;
import java.net.HttpURLConnection;
import org.json.JSONObject;

public class Main extends Activity {
    WebView web;
    String launchChat;
    String launchUrl(){
        String chat=launchChat;
        launchChat=null;
        return Engine.origin+"/"+(chat==null?"":"?chat="+chat);
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        String chat=ConversationAlert.destination(intent);
        if(chat==null)return;
        launchChat=chat;
        if(web!=null)web.loadUrl(launchUrl());
    }
    ValueCallback<Uri[]> chooser;
    String download;
    OutputStream sink;
    boolean closing;
    final android.os.Handler serverLogHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    long serverLogPosition=-1;
    boolean callModelWarningPending,callModelWarningVisible;
    final Runnable serverLogWatcher=new Runnable(){
        public void run(){
            File log=new File(getFilesDir(),"boot.log");
            if(log.isFile())try(RandomAccessFile input=new RandomAccessFile(log,"r")){
                long length=input.length();
                if(serverLogPosition<0||serverLogPosition>length)serverLogPosition=length;
                input.seek(serverLogPosition);
                String line;
                while((line=input.readLine())!=null)
                    if(line.contains("[conversation-call] Chat ")&&line.contains(" has no connection; the call cannot answer"))
                        callModelWarningPending=true;
                serverLogPosition=input.getFilePointer();
            }catch(IOException ignored){}
            showCallModelWarning();
            if(!isFinishing()&&!isDestroyed())serverLogHandler.postDelayed(this,750);
        }
    };
    void startServerLogMonitor(){
        File log=new File(getFilesDir(),"boot.log");
        serverLogPosition=log.isFile()?log.length():0;
        serverLogHandler.removeCallbacks(serverLogWatcher);
        serverLogHandler.postDelayed(serverLogWatcher,750);
    }
    void showCallModelWarning(){
        if(!callModelWarningPending||callModelWarningVisible||web==null||!local(web.getUrl())
            ||isFinishing()||isDestroyed()||!hasWindowFocus())return;
        callModelWarningPending=false;
        callModelWarningVisible=true;
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle("Marinara Calls needs a model")
            .setMessage("Marinara reported that this chat has no model connection, so Calls cannot answer. This can happen when the chat uses “Main” instead of a specific model. In this chat’s settings, select a specific model connection, then try the call again.")
            .setPositiveButton("OK",null).create();
        dialog.setOnDismissListener(ignored->callModelWarningVisible=false);
        dialog.show();
    }
    static final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        launchChat=ConversationAlert.destination(getIntent());
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        access=new Access(this);
        voiceMenu=new VoiceMenu(this);
        PocketTts.get(this).resume();
        vault=new Vault(this);repo=new RepoImport(this);zipPassword=new ZipPassword(this);appUpdates=new AppUpdates(this);
        if(repo.pending.exists()){
            status("Recovering interrupted import…");
            worker.execute(()->{try{Engine.stop();repo.rollback();Engine.remove(repo.work);runOnUiThread(this::initial);}
                catch(Exception e){runOnUiThread(()->error(e.toString()));}});
        }else if(AwayService.running&&Engine.child!=null&&Engine.child.isAlive()&&Engine.token!=null)start();
        else initial();
    }
    Vault vault;
    ZipPassword zipPassword;
    RepoImport repo;
    AppUpdates appUpdates;
    boolean pastinaUpdateCheckStarted;
    void initial(){
        if(!pastinaUpdateCheckStarted){
            pastinaUpdateCheckStarted=true;
            appUpdates.checkBeforeStart(this::initialAfterUpdateCheck);
            return;
        }
        initialAfterUpdateCheck();
    }
    void initialAfterUpdateCheck(){
        if(!new File(getFilesDir(),"engine").exists()&&!new File(getFilesDir(),"previous").exists()&&!new File(getFilesDir(),"data").exists())repo.first();
        else start();
    }
    Access access;
    VoiceMenu voiceMenu;
    Dock dock;
    Bridge bridge;
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request>=101&&request<=103)access.result(request-100);
    }
    @Override protected void onResume(){
        super.onResume();
        access.replies.paused=false;
        if(web!=null&&!closing)AwayService.ensure(this);
        access.replies.trace("App resumed · requested chat refresh="+(web!=null));
        refreshNavigationBar();
        if(access.returning&&access.awaiting>0){access.returning=false;access.result(access.awaiting);}
        if(bridge!=null)bridge.stopCall();
        access.sync();
        if(web!=null)web.evaluateJavascript("window.__pastinaSyncCall?.();window.__pastinaRefresh?.()",null);
        if(dock!=null)dock.schedule();
    }
    @Override protected void onUserLeaveHint(){
        if(bridge!=null)bridge.prepareBackgroundCall();
        super.onUserLeaveHint();
    }
    @Override protected void onPause(){
        if(bridge!=null&&!isFinishing()&&!isChangingConfigurations())bridge.prepareBackgroundCall();
        access.cancelBackup();
        voiceMenu.cancelRecording();
        if(bridge!=null&&CallService.call!=bridge&&bridge.voice!=null)bridge.finish("","aborted");
        access.replies.paused=true;
        access.replies.trace("App paused");
        super.onPause();
    }
    void renew(){
        worker.execute(()->{
            try{
                String value=Engine.read(new File(getFilesDir(),"ready"));
                if(!value.equals(Engine.token)&&value.matches("[0-9a-f]{64}")){
                    runOnUiThread(()->CookieManager.getInstance().setCookie(Engine.origin,"MarinaraAndroidSession="+value+"; Path=/; HttpOnly; SameSite=Strict",ok->{if(ok)Engine.token=value;}));
                }
            }catch(IOException ignored){}
        });
    }
    int webBarColor=0xff16151b;
    void navigationBar(int color){
        android.view.Window window=getWindow();
        if(android.os.Build.VERSION.SDK_INT>=29)window.setNavigationBarContrastEnforced(false);
        window.setNavigationBarColor(color);
        window.setNavigationBarDividerColor(color);
        android.view.View decor=window.getDecorView();
        int flags=decor.getSystemUiVisibility();
        int light=android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        decor.setSystemUiVisibility(Color.luminance(color)>.18?flags|light:flags&~light);
    }
    void refreshNavigationBar(){
        if(web==null)return;
        boolean bottom=dock!=null&&dock.edge==0&&dock.bar.getVisibility()==android.view.View.VISIBLE;
        navigationBar(bottom?ShellMenu.color(this):webBarColor);
    }
    void status(String text){
        LinearLayout box=panel("Pastina Shell",text);
        ProgressBar progress=new ProgressBar(this);
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xffa84452));
        box.addView(progress,new LinearLayout.LayoutParams(panelDp(28),panelDp(28)));
    }
    boolean recovering,starting;
    int panelDp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout panel(String heading,String message){
        navigationBar(0xffffdce9);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[]{0xffffecdb,0xffffe2dc,0xffffdce9}));
        LinearLayout box=new LinearLayout(this);
        box.setGravity(Gravity.CENTER);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(panelDp(24),panelDp(32),panelDp(24),panelDp(28));
        TextView title=new TextView(this);title.setTextSize(26);title.setTextColor(0xff492632);
        title.setGravity(Gravity.CENTER);title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));title.setText(heading);box.addView(title);
        TextView body=new TextView(this);body.setTextSize(15);body.setTextIsSelectable(true);body.setGravity(Gravity.CENTER);
        body.setLineSpacing(panelDp(4),1f);body.setPadding(0,panelDp(14),0,panelDp(20));body.setTextColor(0xff69404a);body.setText(message);
        box.addView(body,new LinearLayout.LayoutParams(-1,-2));
        scroll.addView(box);setContentView(scroll);return box;
    }
    Button action(LinearLayout box,String text,Runnable callback){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->callback.run());
        android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable();
        surface.setCornerRadius(panelDp(15));surface.setColor(0xff96394e);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x35ffffff),surface,null));
        b.setPadding(panelDp(14),panelDp(12),panelDp(14),panelDp(12));
        b.setTextColor(0xffffffff);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=panelDp(8);
        box.addView(b,lp);return b;
    }
    void restartLocal(boolean rebuild){restartLocal(rebuild,false);}
    void restartLocal(boolean rebuild,boolean drill){
        if(download!=null||chooser!=null){
            access.toastMessage("Finish the file transfer first.");return;
        }
        Engine.rebuildRequested=rebuild;
        closeForRestart();
        if(drill){
            status("Stopping Marinara…");
            worker.execute(()->{
                try{Engine.stop();runOnUiThread(()->error("Recovery test. Startup was interrupted once. Choose Retry without updating to resume."));}
                catch(Exception e){runOnUiThread(()->error(e.toString()));}
            });
        }else retry(true);
    }
    void closeForRestart(){
        BackupUpload.clear();
        if(web!=null){
            WebView previous=web;
            web=null;
            bridge.invalidate();
            dock.removeView(previous);dock=null;
            previous.stopLoading();
            previous.clearCache(true);
            previous.destroy();bridge=null;
        }
    }
    void start(){
        recovering=false;starting=true;
        Engine.phase="Preparing the engine…";
        LinearLayout box=panel("Pastina Shell",Engine.phase);
        TextView line=(TextView)box.getChildAt(1);
        ImageView mark=new ImageView(this);
        mark.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        int size=Math.round(92*getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams icon=new LinearLayout.LayoutParams(size,size);
        icon.bottomMargin=size/4;
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(Color.WHITE);shape.setCornerRadius(size*.23f);
        mark.setBackground(shape);mark.setClipToOutline(true);
        box.addView(mark,0,icon);
        boolean alwaysSkip=getSharedPreferences("app",0).getBoolean("skip",false);
        boolean offer=!Engine.skipOnce
            &&(Engine.child==null||!Engine.child.isAlive());
        boolean[] committed={false};
        if(offer){
            Engine.phase=alwaysSkip?"Automatic updates are off. Starting in 3 seconds…":"Checking for updates in 3 seconds…";
            line.setText(Engine.phase);
            Button skip=action(box,alwaysSkip?"Check for updates this time":"Skip this update check",()->{});
            skip.setOnClickListener(v->{
                if(alwaysSkip){
                    if(committed[0]){access.toastMessage("Marinara is already starting.");return;}
                    Engine.checkOnce=true;
                    skip.setEnabled(false);skip.setText("Checking this time");
                    Engine.phase="Preparing to check for updates…";line.setText(Engine.phase);return;
                }
                if(committed[0]){
                    skip.setText("Too late to skip this time. Tap within 3 seconds next time or turn on Skip updates on startup in dock settings.");
                    skip.setSingleLine(false);skip.setEnabled(false);
                    return;
                }
                Engine.skipOnce=true;
                skip.setEnabled(false);skip.setText("Skipping update");
                Engine.phase="Skipping update. Starting installed engine…";
                line.setText(Engine.phase);
            });

        }
        line.postDelayed(new Runnable(){public void run(){
            if(!starting||!line.isAttachedToWindow())return;
            line.setText(Engine.phase);
            line.postDelayed(this,450);
        }},450);
        Runnable launch=()->worker.execute(()->{
            try{
                boolean imported=repo.pending.exists();
                if(imported){
                    try{
                        Engine.launch(getApplicationContext());
                        java.nio.file.Files.delete(repo.pending.toPath());
                    }catch(Exception failure){
                        Engine.stop();repo.rollback();Engine.rebuildRequested=Engine.clientRequested=false;
                        if(repo.sourceZip!=null&&!repo.cleanImport&&repo.sourceZip.isFile()){
                            String detail=String.valueOf(failure.getMessage());
                            int missing=detail.indexOf("Cannot find module");
                            if(missing>=0)detail=detail.substring(missing).split("\\n",2)[0];
                            repo.offerRepair(detail);
                            return;
                        }
                        throw new IOException("Import failed. Previous installation restored. "+failure.getMessage(),failure);
                    }
                    Engine.notice="";
                    try{Engine.remove(repo.work);}catch(IOException ignored){}
                }else Engine.launch(getApplicationContext());
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    starting=false;Engine.skipOnce=false;Engine.checkOnce=false;
                    if(!Engine.notice.isEmpty())Toast.makeText(this,Engine.notice,Toast.LENGTH_LONG).show();
                    if(!Engine.guideError.isEmpty())Toast.makeText(this,"Mari guide unavailable. Check Developer tools → Pastina guide status.",Toast.LENGTH_LONG).show();
                    if(!access.replies.paused&&!closing)AwayService.ensure(this);
                    startServerLogMonitor();
                    CookieManager cookies=CookieManager.getInstance();
                    cookies.setAcceptCookie(true);
                    cookies.setCookie(Engine.origin,"MarinaraAndroidSession="+Engine.token+"; Path=/; HttpOnly; SameSite=Strict",ok->{
                        if(ok){
                            open();
                            if(imported&&!isFinishing()&&!isDestroyed()){
                                if(repo.cleanImport){
                                    new AlertDialog.Builder(this).setTitle("Data restored").setMessage("Marinara started with clean source and your imported data. Your edits remain in the original ZIP. Updates were skipped for this launch.").setPositiveButton("OK",null).show();
                                    return;
                                }
                                boolean updatesOff=getSharedPreferences("app",0).getBoolean("skip",false);
                                new AlertDialog.Builder(this).setTitle("Marinara imported")
                                    .setMessage("Pastina skipped the update for this launch to protect any edits in your ZIP. "+
                                        (updatesOff?"Automatic updates are already off in your settings.":
                                         "Pastina checks for updates when Marinara starts. If you edited the source, keep a copy of your changes or turn off automatic updates in dock settings."))
                                    .setPositiveButton("OK",null).show();
                            }
                        }else error("WebView declined the local session.");
                    });
                });
            }catch(Exception e){runOnUiThread(()->error(e.toString()));}
        });
        if(!offer)launch.run();
        else line.postOnAnimation(new Runnable(){
            int remaining=3;
            public void run(){
                if(isDestroyed()||isFinishing()||!starting||!line.isAttachedToWindow())return;
                if(!line.hasWindowFocus()){
                    line.postDelayed(this,100);
                    return;
                }
                if(remaining>0&&!Engine.skipOnce&&!Engine.checkOnce){
                    Engine.phase=(alwaysSkip?"Automatic updates are off. Starting in ":"Checking for updates in ")+remaining+(remaining==1?" second…":" seconds…");
                    line.setText(Engine.phase);
                    remaining--;
                    line.postDelayed(this,1000);
                    return;
                }
                committed[0]=true;
                if(!Engine.skipOnce)Engine.phase="Preparing the engine…";
                launch.run();
            }
        });
    }
    String failure;
    void error(String message){
        if(isFinishing()||isDestroyed()||closing||recovering)return;
        starting=false;Engine.checkOnce=false;recovering=true;failure=message;Engine.rebuildRequested=false;
        if(web!=null){
            bridge.invalidate();web.destroy();web=null;dock=null;
        }
        recoveryPanel(message);
    }
    void recoveryPanel(String message){
        if(isFinishing()||isDestroyed())return;
        LinearLayout box=panel("Pastina Shell recovery",message.length()>220?"Marinara couldn’t start. Review the details or try again.":message);
        if(message.length()>220)action(box,"View details",()->new AlertDialog.Builder(this).setTitle("Startup details").setMessage(message).setPositiveButton("Close",null).show());
        action(box,"Export pre-Bash backup",this::chooseBackup);
        action(box,"Export recovery ZIP",()->vault.offer(null));
        action(box,"Restore from ZIP",repo::pick);
        action(box,"Developer tools",()->new Developer(this).show());
        action(box,"Retry without updating",()->retry(true));
        action(box,"Retry normally",()->retry(false));
        action(box,"Exit",()->finish());
    }
    void retry(boolean skip){
        Engine.skipOnce=skip;
        status("Restarting…");
        worker.execute(()->{
            try{Engine.stop();runOnUiThread(this::start);}
            catch(Exception e){runOnUiThread(()->{recovering=true;failure=e.toString();recoveryPanel(failure);});}
        });
    }
    boolean local(String url){return url!=null && (url.equals(Engine.origin)||url.startsWith(Engine.origin+"/"));}
    void open(){
        if(isFinishing()||isDestroyed())return;
        if(web!=null){bridge.invalidate();web.destroy();}
        web=new WebView(this){
            @Override protected void onWindowVisibilityChanged(int visibility){
                boolean inCall=bridge!=null&&CallService.call==bridge&&web==this;
                super.onWindowVisibilityChanged(inCall?VISIBLE:visibility);
            }
        };
        bridge=new Bridge(this);
        web.addJavascriptInterface(bridge,"LocalDevice");
        dock=new Dock(this);
        WebSettings s=web.getSettings();
        s.setUserAgentString(s.getUserAgentString()+" MarinaraEngine/Android");
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){
                if(v==web)bridge.invalidate();
            }
            @Override public void onPageCommitVisible(WebView v,String url){if(v==web)bridge.inject(url);}
            @Override public void onPageFinished(WebView v,String url){if(v==web)bridge.inject(url);}
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                String url=r.getUrl().toString();
                if(r.isForMainFrame()&&url.startsWith(Engine.origin+"/api/backup/download/file/")){
                    backup(url);return true;
                }
                if(!r.isForMainFrame()||local(url))return false;
                if(r.hasGesture() && "https".equals(r.getUrl().getScheme())){
                    try{startActivity(new Intent(Intent.ACTION_VIEW,r.getUrl()));}catch(ActivityNotFoundException ignored){}
                }
                return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                String url=r.getUrl().toString();
                if(r.isForMainFrame()&&url.startsWith(Engine.origin+"/api/backup/download/file/")){
                    v.post(()->backup(url));
                    return new WebResourceResponse("text/plain","UTF-8",204,"No Content",null,new ByteArrayInputStream(new byte[0]));
                }
                return null;
            }
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                if(v==web)error("Android closed the WebView process.");
                return true;
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                if(r.isForMainFrame() && e.getErrorCode()!=ERROR_UNKNOWN)error(e.getDescription().toString());
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest request){access.capture(request);}
            @Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> cb,FileChooserParams params){
                if(!local(view.getUrl()))return false;
                if(chooser!=null)chooser.onReceiveValue(null);
                chooser=cb;
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);
                startActivityForResult(i,1);return true;
            }
        });
        web.setDownloadListener((url,ua,disp,type,len)->{
            if(download!=null||!local(web.getUrl())||!(local(url)||url.startsWith("blob:"+Engine.origin+"/")))return;
            download=url;
            if(url.startsWith("blob:"))web.evaluateJavascript("window.__localSave=fetch("+JSONObject.quote(url)+").then(r=>r.blob())",null);
            String mime=type==null||type.isEmpty()?"application/octet-stream":type;
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mime).putExtra(Intent.EXTRA_TITLE,URLUtil.guessFileName(url,disp,mime)),2);
        });
        setContentView(dock);refreshNavigationBar();web.loadUrl(launchUrl());
        WebView current=web;
        web.postDelayed(new Runnable(){int tick=0;public void run(){
            if(current!=web||recovering)return;
            if(++tick%30==0)renew();
            if(closing||isDestroyed()||isFinishing())return;
            if(Engine.child==null||!Engine.child.isAlive()){error("The local server stopped.");return;}
            web.postDelayed(this,4000);
        }},4000);
    }
    File pendingLogExport;
    void saveLog(File source,String title){
        if(source==null||!source.isFile()){Toast.makeText(this,"Log file is unavailable.",Toast.LENGTH_LONG).show();return;}
        pendingLogExport=source;
        String safe=title.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+","-");
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"pastina-"+safe+".txt");
        startActivityForResult(intent,16);
    }
    void saveLogToUri(File source,Uri destination){
        worker.execute(()->{
            boolean ok=false;
            try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(destination,"wt")){
                if(out==null)throw new IOException();
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1)out.write(buf,0,n);
                ok=true;
            }catch(Exception ignored){}
            boolean saved=ok;
            runOnUiThread(()->Toast.makeText(this,saved?"Full log saved.":"Could not save log.",Toast.LENGTH_LONG).show());
        });
    }
    void backup(String url){
        if(download!=null||isFinishing()||isDestroyed())return;
        download=url;
        String name="marinara-backup-"+java.time.LocalDate.now()+".zip";
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/zip").putExtra(Intent.EXTRA_TITLE,name),2);
    }
    File backupFolder(){return new File(getNoBackupFilesDir(),"before-bash");}

    void chooseBackup(){
        File[] files=BashBackup.list(backupFolder());
        if(files.length==0){access.toastMessage("No pre-Bash backups saved yet.");return;}
        String[] names=new String[files.length];
        java.text.DateFormat format=java.text.DateFormat.getDateTimeInstance();
        for(int i=0;i<files.length;i++)names[i]=(i==0?"Latest  ·  ":"Previous  ·  ")+format.format(new java.util.Date(files[i].lastModified()))+
            "  ·  "+android.text.format.Formatter.formatFileSize(this,files[i].length());
        new AlertDialog.Builder(this).setTitle("Export a pre-Bash backup").setItems(names,(d,i)->{
            vault.offer(files[i]);
        }).setNegativeButton("Close",null).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(appUpdates!=null&&appUpdates.activityResult(request))return;
        if(request==75){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null)new ImportPages(this,repo).save(data.getData());
            return;
        }
        if(request==18){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null)voiceMenu.imported(data.getData());
            return;
        }
        if(request==16){
            File source=pendingLogExport;pendingLogExport=null;
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&source!=null)saveLogToUri(source,data.getData());
            return;
        }

        if(request==ZipPassword.PICK_TEXT){
            zipPassword.picked(result==RESULT_OK&&data!=null?data.getData():null);
            return;
        }
        if(request==71||request==72||request==73){
            Uri uri=result==RESULT_OK&&data!=null?data.getData():null;
            if(request==73){if(uri!=null)repo.read(uri);}
            else vault.save(request,uri);
            return;
        }
        if(request==8&&bridge!=null){bridge.screenResult(result,data);return;}
        if(request==1 && chooser!=null){
            Uri[] files=null;
            if(result==RESULT_OK && data!=null){
                ClipData clip=data.getClipData();
                if(clip!=null){
                    files=new Uri[clip.getItemCount()];
                    for(int i=0;i<files.length;i++)files[i]=clip.getItemAt(i).getUri();
                }else if(data.getData()!=null)files=new Uri[]{data.getData()};
            }
            BackupUpload.handle(this,files);return;
        }
        if(request!=2||download==null)return;
        if(result!=RESULT_OK||data==null||data.getData()==null){download=null;web.evaluateJavascript("delete window.__localData;delete window.__localSave",null);return;}
        Uri uri=data.getData();
        String url=download;
        String cookie=CookieManager.getInstance().getCookie(Engine.origin);
        worker.execute(()->{
            try{
                sink=getContentResolver().openOutputStream(uri);
                if(sink==null)throw new IOException();
                if(url.equals("native")){runOnUiThread(()->chunk(0,0));return;}
                if(url.startsWith("blob:")){runOnUiThread(()->chunk(0,0));return;}
                HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
                conn.setInstanceFollowRedirects(false);conn.setRequestProperty("Cookie",cookie);
                conn.setConnectTimeout(15000);conn.setReadTimeout(120000);
                if(conn.getResponseCode()!=200)throw new IOException();
                boolean backup=url.startsWith(Engine.origin+"/api/backup/download/file/");
                if(backup && !String.valueOf(conn.getContentType()).startsWith("application/zip"))throw new IOException();
                long size=conn.getContentLengthLong(),received=0;
                try(InputStream in=conn.getInputStream()){
                    byte[] buf=new byte[65536];int n;
                    while((n=in.read(buf))!=-1){sink.write(buf,0,n);received+=n;}
                    if(backup&&(received==0||(size>0&&size!=received)))throw new IOException();
                }
                complete(true);
            }catch(Exception e){complete(false);}
        });
    }
    void chunk(int offset,int tries){
        if(isDestroyed()||!local(web.getUrl())||tries>300){complete(false);return;}
        String js=tries==0?"window.__piece=null;window.__localSave.then(b=>{if(b.size<="+offset+"){window.__piece='end';return}let r=new FileReader();r.onload=()=>window.__piece=r.result.split(',')[1];r.readAsDataURL(b.slice("+offset+","+(offset+196608)+"))});null":"window.__piece";
        boolean direct="native".equals(download);
        if(direct)js="window.__localData==null?'fail':window.__localData.length<="+offset+"?'end':window.__localData.slice("+offset+","+(offset+262144)+")";
        web.evaluateJavascript(js,val->{
            if("\"fail\"".equals(val)){complete(false);return;}
            if(val==null||val.equals("null")){web.postDelayed(()->chunk(offset,tries+1),40);return;}
            if(val.equals("\"end\"")){complete(true);return;}
            worker.execute(()->{
                try{
                    byte[] b=android.util.Base64.decode(val.substring(1,val.length()-1),0);
                    sink.write(b);runOnUiThread(()->chunk(offset+(direct?262144:b.length),0));
                }catch(Exception e){complete(false);}
            });
        });
    }
    void complete(boolean success){
        try{if(sink!=null)sink.close();}catch(Exception e){success=false;}
        sink=null;
        String text=success?"File saved":"Could not save file";
        runOnUiThread(()->{
            download=null;
            if(!isDestroyed()&&web!=null)web.evaluateJavascript("delete window.__localData;delete window.__localSave;delete window.__piece",null);
            Toast.makeText(this,text,Toast.LENGTH_SHORT).show();
        });
    }
    @Override public void onBackPressed(){
        if(web==null){moveTaskToBack(true);return;}
        if(Screen.target==bridge){bridge.stopShare();return;}
        if(web.canGoBack()){web.goBack();return;}
        new AlertDialog.Builder(this).setTitle("Stop Pastina Shell?").setMessage("This ends the local server and any active generations.")
          .setPositiveButton("Stop and exit",(d,w)->{
              closing=true;stopService(new Intent(this,AwayService.class));PocketTts.get(this).stop();status("Stopping Pastina Shell…");
              worker.execute(()->{
                  Process p=Engine.child;
                  if(p!=null){
                      p.destroy();
                      try{if(!p.waitFor(8,java.util.concurrent.TimeUnit.SECONDS))p.destroyForcibly();}catch(Exception ignored){}
                  }
                  Engine.token=null;runOnUiThread(this::finish);
              });
          }).setNegativeButton("Cancel",null).show();
    }
    @Override protected void onDestroy(){
        BackupUpload.clear();
        if(chooser!=null)chooser.onReceiveValue(null);
        if(bridge!=null)bridge.invalidate();
        if(web!=null)web.destroy();
        serverLogHandler.removeCallbacks(serverLogWatcher);
        if(access.replies.host==this){
            if(!closing&&AwayService.running)new Access(getApplicationContext());
            else access.replies.close();
        }
        super.onDestroy();
    }
}
