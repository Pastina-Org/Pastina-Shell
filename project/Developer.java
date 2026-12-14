package local.marinara.standalone;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

final class Developer {
    final Main host;
    final File home,root;
    Developer(Main a){host=a;home=a.getFilesDir();root=new File(home,"engine");}
    int dp(int n){return Math.round(n*host.getResources().getDisplayMetrics().density);}
    void toast(String s){Toast.makeText(host,s,Toast.LENGTH_LONG).show();}
    void menu(String title,LinkedHashMap<String,Runnable> actions,boolean nested){
        String[] labels=actions.keySet().toArray(new String[0]);
        AlertDialog.Builder builder=new ShellMenu(host).setTitle(title)
            .setItems(labels,(d,n)->actions.get(labels[n]).run());
        if(nested)builder.setNegativeButton("Back",(d,w)->show());
        else builder.setNegativeButton("Close",null);
        builder.show();
    }
    void show(){
        boolean running=host.web!=null&&Engine.child!=null&&Engine.child.isAlive();
        LinkedHashMap<String,Runnable> items=new LinkedHashMap<>();
        items.put("Bash console",()->new Console().open());
        items.put("Restart Marinara",()->confirm(0));
        if(running)items.put("Professor Mari’s Bash access  ·  "+(Engine.bash?"On":"Off"),()->host.access.ask(0));
        items.put("Browse and edit source",()->new Browser().open());
        items.put("Logs  ›",this::logs);
        items.put("Backups  ›",this::backups);
        items.put("Build and restart  ›",this::builds);
        items.put("Copy device information",()->ShellMenu.report(host));
        if(ShellMenu.unlocked){
            items.put("Pastina diagnostics  ›",this::diagnostics);
            items.put("Pastina build channel  ·  "+("dev".equals(host.appUpdates.channel())?"Dev":"Stable"),host.appUpdates::chooseChannel);
        }
        menu("Developer tools",items,false);
    }
    void backups(){
        LinkedHashMap<String,Runnable> items=new LinkedHashMap<>();
        boolean running=host.web!=null&&Engine.child!=null&&Engine.child.isAlive();
        if(running)items.put("Export full Marinara ZIP",()->{
            if(host.download!=null||host.chooser!=null||host.bridge!=null&&host.bridge.callState!=0){
                toast("Finish calls and file transfers before exporting.");return;
            }
            host.vault.offer(null);
        });
        items.put("Export pre-Bash backup",host::chooseBackup);
        menu("Backups",items,true);
    }
    void builds(){
        LinkedHashMap<String,Runnable> items=new LinkedHashMap<>();
        items.put("Restart With Rebuild",()->confirm(1));
        items.put("Recompile, Rebuild, and Restart",()->confirm(2));
        menu("Build and restart",items,true);
    }
    void logs(){
        LinkedHashMap<String,Runnable> items=new LinkedHashMap<>();
        items.put("Live server log",()->log("Server log","boot.log"));
        items.put("Local model log",()->log("Local model log","data/sidecar-runtime/server.log"));
        items.put("Update log",()->log("Update log","update.log"));
        items.put("Build log",()->log("Build log","build.log"));
        menu("Logs",items,true);
    }
    void callLayouts(){
        SharedPreferences prefs=host.access.prefs;
        CheckBox cycle=new CheckBox(host);
        cycle.setText("Show Next layout in expanded call notifications");
        cycle.setChecked(prefs.getBoolean("compareCalls",false));
        cycle.setOnCheckedChangeListener((button,on)->prefs.edit().putBoolean("compareCalls",on).apply());
        LinearLayout box=new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(14),dp(20),0);
        TextView title=new TextView(host);
        title.setText("Call notification layout");
        title.setTextSize(20);
        box.addView(title);
        box.addView(cycle);
        TextView hint=new TextView(host);
        hint.setText("Switch apps during a call with a portrait. Android may move controls into the expanded view. Selections are saved.");
        box.addView(hint);
        new ShellMenu(host).setCustomTitle(box)
            .setSingleChoiceItems(Arrays.copyOf(CallService.layouts,CallService.count()),CallService.layout(host),
                (dialog,index)->prefs.edit().putInt("callLayout",index).apply())
            .setNeutralButton("Reset",(dialog,w)->prefs.edit().remove("callLayout").remove("compareCalls").apply())
            .setPositiveButton("Done",null).show();
    }
    void diagnostics(){
        LinkedHashMap<String,Runnable> items=new LinkedHashMap<>();
        items.put("Away message notifications",()->{
            Output page=new Output("Away message notifications");
            page.open();page.write(host.access.replies.status(),true);
        });
        items.put("Autonomous message test · "+(host.access.replies.actions.debugChat==null?"Off":"On"),host.access.replies.actions::toggle);
        boolean tracing=host.access.prefs.getBoolean("vad",false);
        items.put("Background speech diagnostics · "+(tracing?"On":"Off"),()->{
            new ShellMenu(host).setTitle("Background speech diagnostics")
                .setMessage("Keep up to two minutes of readings in memory. Speak during a background call, then return here to view the report. Expected sampling is about 8 Hz. Marinara ends a turn after 3 seconds below 0.013 RMS. Quiet time is estimated.")
                .setPositiveButton(tracing?"Turn off":"Enable",(d,w)->{Bridge.vad.clear();host.access.prefs.edit().putBoolean("vad",!tracing).apply();})
                .setNeutralButton("View report",(d,w)->{Output page=new Output("Background speech");page.open();page.write(Bridge.vad.isEmpty()?"No readings yet.":String.join("\n",Bridge.vad),true);})
                .setNegativeButton("Close",null).show();
        });
        items.put("Call notification layout · "+(CallService.layout(host)+1),this::callLayouts);
        if(host.web!=null)items.put("Test crash recovery",()->new ShellMenu(host)
            .setTitle("Test crash recovery?")
            .setMessage("This stops Marinara and simulates one failed startup. Save drafts first. Choose Retry without updating on the recovery screen to resume.")
            .setPositiveButton("Run test",(d,w)->host.restartLocal(false,true))
            .setNegativeButton("Cancel",null).show());
        items.put("Calls package status",this::calls);
        items.put("Package activation",this::packageActivation);
        items.put("Browser dictation",()->{
            Output page=new Output("Browser dictation");
            page.open();page.write(Bridge.dictationStatus,true);
        });
        items.put("Pastina guide status",()->log("Pastina guide status","guide.log"));
        items.put("Check llama.cpp",this::checkLlama);
        items.put("Local inference diagnostic",this::probe);
        menu("Diagnostics",items,true);
    }
    void packageActivation(){
        Output page=new Output("Package activation");
        page.open();page.write("Reading package status…",true);
        Main.worker.execute(()->{
            String result;
            try{result=Engine.session+"\n\n"+PackageActivation.read(Engine.origin,Engine.token,new File(home,"boot.log"));}
            catch(Exception e){result="Package status unavailable. Open Logs → Live server log."; }
            String text=result;
            host.runOnUiThread(()->page.write(text,true));
        });
    }
    void calls(){
        Output page=new Output("Calls package status");
        page.open();page.write("Checking the running server…",true);
        Main.worker.execute(()->{
            String result;
            try{
                if(Engine.child==null||!Engine.child.isAlive())result="Start Marinara to check Calls.";
                else result=Engine.session+"\n\n"+CallsStatus.read(Engine.origin,Engine.token);
            }catch(Exception e){result="Could not check Calls ("+e.getClass().getSimpleName()+"). Check Logs → Live server log.";}
            String text=result;
            host.runOnUiThread(()->page.write(text,true));
        });
    }
    void probe(){
        Output page=new Output("Local inference diagnostic");
        page.open();
        android.os.PowerManager power=host.getSystemService(android.os.PowerManager.class);
        page.write("Thermal status 0 normal, 1 light, 2 moderate, 3 severe, 4 critical, 5 emergency, 6 shutdown.\n",true);
        new Thread(()->{
            Process p=null;
            try{
                p=Engine.tool(host,home+"/bin/node",home+"/probe.cjs").start();
                try(BufferedReader in=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8))){
                    String line;
                    while((line=in.readLine())!=null){
                        String status="";
                        if(line.contains("s available=")){
                            status="Power saver="+power.isPowerSaveMode();
                            if(android.os.Build.VERSION.SDK_INT>=29)status+=" thermal="+power.getCurrentThermalStatus();
                            status+="\n";
                        }
                        String text=status+line+"\n";
                        host.runOnUiThread(()->page.write(text,false));
                    }
                }
                int code=p.waitFor();
                if(code!=0)host.runOnUiThread(()->page.write("Diagnostic exited "+code,false));
            }catch(Exception e){host.runOnUiThread(()->page.write(e.toString(),false));}
            finally{if(p!=null&&p.isAlive())p.destroyForcibly();}
        },"inference-check").start();
    }
    void checkLlama(){
        Output page=new Output("llama.cpp check");page.open();
        page.write("Checking executable discovery and library loading…\n",true);
        Main.worker.execute(()->{
            File output=null;
            String result;
            try{
                output=File.createTempFile("llama-check-",".txt",host.getCacheDir());
                File bin=new File(host.getFilesDir(),"bin");
                String server=new File(bin,"llama-server").getAbsolutePath();
                String which=new File(bin,"which").getAbsolutePath();
                for(String[] command:new String[][]{{which,"llama-server"},{server,"--version"},{server,"--list-devices"}}){
                    Process p=Engine.tool(host,command).redirectOutput(ProcessBuilder.Redirect.appendTo(output)).start();
                    if(!p.waitFor(20,TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("Timed out");}
                    if(p.exitValue()!=0)throw new IOException(command[0]+" exited with "+p.exitValue());
                }
                result="Runtime check passed. CPU inference is available for testing. No model was loaded. An empty accelerator list is normal.\n\n"+Engine.read(output);
            }catch(Exception e){
                result="Runtime check failed. "+e.getMessage();
                try{if(output!=null)result+="\n"+Engine.read(output);}catch(IOException ignored){}
            }finally{if(output!=null)output.delete();}
            String text=result;
            host.runOnUiThread(()->page.write(text,true));
        });
    }
    void confirm(int mode){
        String[] names={"Restart Marinara","Restart With Rebuild","Recompile, Rebuild, and Restart"};
        String[] details={"Restart the server and reload the WebView.","Use this after editing how Marinara works behind the scenes. It rebuilds the server and shared code, then restarts.","Use this to make your interface edits appear in Marinara. It also rebuilds the server before restarting."};
        new ShellMenu(host).setTitle(names[mode]+"?")
            .setMessage(details[mode]+"\n\nThis skips updates, stops active generations and resets Mari’s Bash access. Unsent text may be lost.")
            .setPositiveButton("Restart",(d,w)->{Engine.clientRequested=mode==2;host.restartLocal(mode!=0);}).setNegativeButton("Cancel",null).show();
    }
    LinearLayout box(boolean row){
        LinearLayout v=new LinearLayout(host);v.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    TextView text(String value,int size){
        TextView t=new TextView(host);t.setTextSize(size);t.setTextColor(0xffe8e9f0);t.setText(value);t.setPadding(dp(6),dp(5),dp(6),dp(5));return t;
    }
    Button button(String label,Runnable fn){
        Button b=new Button(host);b.setText(label);b.setTextSize(13);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setOnClickListener(v->fn.run());return b;
    }
    void fill(LinearLayout parent,View v){
        boolean row=parent.getOrientation()==LinearLayout.HORIZONTAL;
        parent.addView(v,new LinearLayout.LayoutParams(row?0:-1,row?-2:0,1));
    }
    EditText input(String hint,boolean multi){
        EditText e=new EditText(host);e.setHint(hint);e.setTypeface(Typeface.MONOSPACE);e.setTextSize(14);
        e.setSingleLine(!multi);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD|(multi?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|(multi?0:EditorInfo.IME_ACTION_SEND));
        return e;
    }
    class Page {
        final Dialog dialog=new Dialog(host,android.R.style.Theme_Material_NoActionBar);
        final LinearLayout view=box(false),header=box(true);
        final TextView title=text("",16);
        Page(String name){
            title.setText(name);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.START);
            view.setPadding(dp(10),dp(6),dp(10),dp(6));view.setBackgroundColor(0xff181922);
            header.addView(button("Back",this::back));fill(header,title);view.addView(header);
            dialog.setContentView(view);
            dialog.setOnKeyListener((d,key,event)->{
                if(key!=KeyEvent.KEYCODE_BACK)return false;
                if(event.getAction()==KeyEvent.ACTION_UP)back();
                return true;
            });
            dialog.setOnDismissListener(d->close());
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        void open(){dialog.show();dialog.getWindow().setLayout(-1,-1);}
        void back(){dialog.dismiss();}
        void close(){}
    }
    class Output extends Page {
        final TextView body=text("",13);
        final ScrollView scroll=new ScrollView(host);
        final EditText search=input("Filter log text",false);
        final StringBuilder complete=new StringBuilder();
        Output(String label){
            super(label);body.setTypeface(Typeface.MONOSPACE);body.setTextIsSelectable(true);
            LinearLayout actions=box(true);
            actions.addView(button("Copy all",()->{
                if(fileToSave!=null){copyLog(fileToSave);return;}
                copyText(this instanceof Console?TerminalText.plain(complete):complete.toString());
            }));
            Button save=button("Save .txt",()->host.saveLog(fileToSave,label));
            save.setVisibility(View.GONE);
            actions.addView(save);
            saveLogButton=save;
            view.addView(actions);view.addView(search);
            search.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){render();}
                public void afterTextChanged(Editable e){}
            });
            scroll.addView(body);fill(view,scroll);
        }
        File fileToSave;
        final Button saveLogButton;
        int searchGeneration;
        final Runnable searchFile=()->{
            File source=fileToSave;
            String query=search.getText().toString().toLowerCase(Locale.ROOT);
            int generation=searchGeneration;
            Main.worker.execute(()->{
                StringBuilder matches=new StringBuilder();
                try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(source),StandardCharsets.UTF_8))){
                    String line;
                    while((line=in.readLine())!=null){
                        if(line.toLowerCase(Locale.ROOT).contains(query)){
                            matches.append(line,0,Math.min(12000,line.length())).append((char)10);
                            if(matches.length()>200000){
                                matches.append("More matches exist. Narrow the filter or save the full log.");
                                break;
                            }
                        }
                    }
                }catch(IOException e){matches.append("Could not read log.");}
                String result=matches.length()==0?"No matching lines.":matches.toString();
                host.runOnUiThread(()->{
                    if(dialog.isShowing()&&searchGeneration==generation)body.setText(result);
                });
            });
        };
        void render(){
            ++searchGeneration;
            view.removeCallbacks(searchFile);
            String query=search.getText().toString().toLowerCase(Locale.ROOT);
            if(query.isEmpty()){body.setText(display(complete.toString()));return;}
            if(fileToSave!=null){view.postDelayed(searchFile,250);return;}
            StringBuilder result=new StringBuilder();
            for(String line:complete.toString().split("\n",-1))
                if(line.toLowerCase(Locale.ROOT).contains(query))result.append(line).append('\n');
            body.setText(display(result.toString()));
        }
        CharSequence display(String content){return content;}
        void write(String s,boolean replace){
            if(!dialog.isShowing())return;
            boolean follow=body.length()==0||!scroll.canScrollVertically(1);
            if(replace)complete.setLength(0);
            complete.append(s);
            if(complete.length()>2000000)complete.delete(0,complete.length()-1500000);
            if(search.length()==0)body.setText(display(complete.toString()));else if(fileToSave==null)render();
            if(follow)scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
        }
    }
    void copyText(String text){
        try{
            host.getSystemService(android.content.ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("Pastina log",text));
            toast("Copied all log text");
        }catch(RuntimeException e){toast("Clipboard limit reached. Use Save .txt.");}
    }
    void copyLog(File file){
        Main.worker.execute(()->{
            String result=null;
            try(InputStream in=new FileInputStream(file)){
                byte[] buf=new byte[32768];int n;
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                while((n=in.read(buf))!=-1){
                    if(out.size()+n>400000)throw new IOException();
                    out.write(buf,0,n);
                }
                result=out.toString("UTF-8");
            }catch(IOException ignored){}
            String text=result;
            host.runOnUiThread(()->{
                if(text==null)toast("Log too large or unavailable. Use Save .txt.");else copyText(text);
            });
        });
    }
    void log(String label,String name){
        Output page=new Output(label);
        File file=new File(home,name);
        page.fileToSave=file;
        page.saveLogButton.setVisibility(View.VISIBLE);
        page.open();
        page.view.post(new Runnable(){
            long size=-1,modified=-1;
            public void run(){
                if(!page.dialog.isShowing())return;
                if(size!=file.length()||modified!=file.lastModified()){
                    size=file.length();modified=file.lastModified();
                    if(size==0)page.write("No entries yet.",true);
                    else try(RandomAccessFile in=new RandomAccessFile(file,"r")){
                        byte[] data=new byte[(int)Math.min(size,2000000)];
                        in.seek(size-data.length);in.readFully(data);
                        page.write(new String(data,StandardCharsets.UTF_8),true);
                    }catch(IOException e){page.write(e.toString(),true);}
                }
                page.view.postDelayed(this,1100);
            }
        });
    }
    class Console extends Output {
        final ExecutorService writer=Executors.newSingleThreadExecutor();
        final EditText cmd=input("Bash command",false);
        final StringBuilder buffer=new StringBuilder();
        volatile Process shell;
        volatile boolean closed;
        String last="";
        Console(){
            super("Bash console");
            body.setTextColor(0xffd9e1e9);body.setPadding(dp(14),dp(12),dp(14),dp(12));
            body.setTextSize(14);body.setLineSpacing(dp(4),1f);
            body.setFontFeatureSettings("tnum");
            scroll.setBackgroundColor(0xff101419);
            scroll.setFillViewport(true);
            cmd.setTypeface(Typeface.MONOSPACE);
            cmd.setImeOptions(EditorInfo.IME_ACTION_SEND);
            view.addView(text("Local shell with app permissions. Commands can change private files. Independent of Mari’s access.",12));
            LinearLayout controls=box(true);
            controls.addView(button("Last",()->{cmd.setText(last);cmd.setSelection(last.length());}));
            fill(controls,cmd);controls.addView(button("Send",this::send));view.addView(controls);
            cmd.setOnEditorActionListener((v,id,event)->{
                if(id==EditorInfo.IME_ACTION_SEND||event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_DOWN){send();return true;}
                return false;
            });
        }
        @Override void open(){
            super.open();
            write("\u001b[36mWorking directory: "+root+"\u001b[0m\n",false);
            view.post(new Runnable(){public void run(){
                if(closed)return;
                synchronized(buffer){if(buffer.length()>0){write(buffer.toString(),false);buffer.setLength(0);}}
                view.postDelayed(this,120);
            }});
            new Thread(()->{
                try{
                    Process p=Engine.tool(host,home+"/bin/bash","--noprofile","--norc","-s").start();
                    shell=p;
                    if(closed){p.destroyForcibly();return;}
                    try(Reader in=new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8)){
                        char[] data=new char[4096];int n;
                        while(!closed&&(n=in.read(data))>=0)append(new String(data,0,n));
                    }
                    if(!closed)append("\nShell exited ("+p.waitFor()+"). Reopen the console to restart.\n");
                }catch(Exception e){append(e+"\n");}
            },"local-console").start();
        }
        @Override CharSequence display(String content){return TerminalText.colors(content);}
        void append(String s){
            synchronized(buffer){
                buffer.append(s);
                if(buffer.length()>100000)buffer.delete(0,buffer.length()-80000);
            }
        }
        void send(){
            Process p=shell;
            if(p==null||!p.isAlive()){toast("Shell is not running");return;}
            String s=cmd.getText().toString();cmd.setText("");last=s;append("\u001b[1;32m$ "+s+"\u001b[0m\n");
            writer.execute(()->{
                try{p.getOutputStream().write((s+"\n").getBytes(StandardCharsets.UTF_8));p.getOutputStream().flush();}
                catch(IOException e){append(e+"\n");}
            });
        }
        @Override void close(){
            closed=true;writer.shutdownNow();Process p=shell;if(p!=null)p.destroyForcibly();
        }
    }
    class Browser extends Page {
        File current=root;
        final ListView list=new ListView(host);
        final EditText filter=input("Filter this folder",false);
        File[] files=new File[0];
        final ArrayList<File> shown=new ArrayList<>();
        Browser(){
            super("Engine");
            view.addView(filter);fill(view,list);
            filter.addTextChangedListener(new TextWatcher(){
                public void onTextChanged(CharSequence s,int start,int before,int count){display();}
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void afterTextChanged(Editable e){}
            });
            list.setOnItemClickListener((parent,v,i,id)->{
                File f=shown.get(i);
                if(Files.isSymbolicLink(f.toPath())){toast("Use the console for symbolic links.");return;}
                if(f.isDirectory())folder(f);else edit(f);
            });
        }
        @Override void open(){super.open();folder(root);}
        @Override void back(){if(current.equals(root))super.back();else folder(current.getParentFile());}
        void folder(File dir){
            File[] entries=dir.listFiles();
            if(entries==null){toast("Cannot open this folder");return;}
            current=dir;title.setText("engine"+dir.toString().substring(root.toString().length()));
            Arrays.sort(entries,Comparator.comparing((File f)->!f.isDirectory()).thenComparing(File::getName,String.CASE_INSENSITIVE_ORDER));
            files=entries;filter.setText("");display();
        }
        void display(){
            ArrayList<String> labels=new ArrayList<>();shown.clear();
            String needle=filter.getText().toString().toLowerCase(Locale.ROOT);
            for(File f:files)if(f.getName().toLowerCase(Locale.ROOT).contains(needle)){
                shown.add(f);labels.add(f.getName()+(f.isDirectory()?"/":""));
            }
            list.setAdapter(new ArrayAdapter<String>(dialog.getContext(),android.R.layout.simple_list_item_1,labels));
        }
        void edit(File f){
            try{
                if(!f.isFile()||f.length()>1048576)throw new IOException("Select a text file under 1 MiB");
                byte[] bytes=Files.readAllBytes(f.toPath());
                String content=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
                if(content.indexOf(0)>=0)throw new IOException("Binary file");
                new Editor(f,content).open();
            }catch(IOException e){toast(e.toString());}
        }
    }
    class Editor extends Page {
        final File file;
        String saved;
        final EditText field=input("Source",true);
        Editor(File f,String content){
            super(f.getName());file=f;saved=content;
            field.setGravity(Gravity.TOP|Gravity.LEFT);field.setHorizontallyScrolling(true);field.setText(content);
            field.setSelection(0);fill(view,field);
            header.addView(button("Save",this::save));
        }
        void save(){
            try{
                String value=field.getText().toString();
                Path p=file.toPath();
                if(!file.getCanonicalPath().startsWith(root.getCanonicalPath()+"/")||Files.isSymbolicLink(p)||
                    !Arrays.equals(Files.readAllBytes(p),saved.getBytes(StandardCharsets.UTF_8)))throw new IOException("File changed. Reopen it before saving.");
                Path temp=Files.createTempFile(p.getParent(),".editing-",".tmp");
                try{
                    Files.write(temp,value.getBytes(StandardCharsets.UTF_8));
                    Files.move(temp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                }finally{Files.deleteIfExists(temp);}
                saved=value;toast("Saved locally");
            }catch(IOException e){toast(e.toString());}
        }
        @Override void back(){
            if(saved.contentEquals(field.getText()))super.back();
            else new ShellMenu(host).setTitle("Discard unsaved changes?").setPositiveButton("Discard",(d,w)->dialog.dismiss()).setNegativeButton("Keep editing",null).show();
        }
    }
}
