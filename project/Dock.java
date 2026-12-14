package local.marinara.standalone;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

final class Dock extends FrameLayout {
    final Main host;
    final SharedPreferences prefs;
    final LinearLayout bar;
    final View handle;
    final String[] edges={"Bottom","Top","Left","Right"};
    final String[] labels={"Developer tools","Microphone","Camera","Notifications","Screen sharing","Dock settings"};
    final int[] gravity={Gravity.BOTTOM,Gravity.TOP,Gravity.LEFT,Gravity.RIGHT};
    int edge;
    boolean auto,grip,shown,tracking,dragging;
    float pos,x,y,start;
    final Runnable timeout=()->{if(auto)display(false);};
    int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    boolean vertical(){return edge>=2;}
    Dock(Main a){
        super(a);
        host=a;prefs=a.getSharedPreferences("dock",0);
        addView(a.web,new LayoutParams(-1,-1));
        bar=new LinearLayout(a);
        bar.setGravity(Gravity.CENTER);bar.setBackgroundColor(0xff181922);
        bar.setElevation(dp(3));addView(bar);
        for(int i=0;i<labels.length;i++){
            final int id=i;
            View v=new Glyph(i);
            v.setContentDescription(labels[i]);v.setTooltipText(labels[i]);
            v.setFocusable(true);
            v.setOnClickListener(b->{if(id==5)settings();else if(id==0)new Developer(host).show();else if(id==1)host.voiceMenu.microphone();else if(id==3)host.access.replies.settings();else host.access.ask(id);});
            bar.addView(v);
        }
        handle=new View(a);
        GradientDrawable shape=new GradientDrawable();
        shape.setCornerRadius(dp(8));shape.setColor(0xc68595b4);
        handle.setBackground(shape);
        handle.setContentDescription("Show controls. Drag to move.");
        handle.setOnClickListener(v->display(true));
        addView(handle);
        load();
    }
    int taps;
    long lastTap;
    void load(){
        bar.setBackgroundColor(ShellMenu.color(host));
        for(int i=0;i<bar.getChildCount();i++)bar.getChildAt(i).invalidate();
        edge=prefs.getInt("edge",0);auto=prefs.getBoolean("auto",true);
        grip=prefs.getBoolean("grip",true);pos=prefs.getFloat("pos"+edge,.5f);
        bar.setOrientation(vertical()?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        bar.setLayoutParams(new LayoutParams(vertical()?dp(40):-1,vertical()?-1:dp(40),gravity[edge]));
        for(int i=0;i<bar.getChildCount();i++){
            bar.getChildAt(i).setLayoutParams(new LinearLayout.LayoutParams(vertical()?-1:0,vertical()?0:-1,1));
        }
        display(true);
        Main.worker.execute(()->Engine.publishGuide(host.getApplicationContext()));
    }
    void refresh(){
        for(int i=0;i<5;i++){
            View v=bar.getChildAt(i);boolean on=host.access.enabled(i);
            v.setContentDescription(labels[i]+(i==0?" • Mari Bash":"")+(on?" on":" off"));v.invalidate();
        }
    }
    void schedule(){
        removeCallbacks(timeout);
        if(auto&&shown)postDelayed(timeout,4800);
    }
    void display(boolean show){
        shown=show;
        bar.setVisibility(show?VISIBLE:GONE);
        host.refreshNavigationBar();
        handle.setVisibility(!show&&grip?VISIBLE:GONE);
        LayoutParams web=new LayoutParams(-1,-1);
        int m=show?dp(40):0;
        web.setMargins(edge==2?m:0,edge==1?m:0,edge==3?m:0,edge==0?m:0);
        host.web.setLayoutParams(web);
        place();refresh();schedule();
    }
    int travel(){return Math.max(1,(vertical()?getHeight()-getPaddingBottom():getWidth())-dp(48));}
    void place(){
        LayoutParams p=new LayoutParams(vertical()?dp(7):dp(48),vertical()?dp(48):dp(7),gravity[edge]|(vertical()?Gravity.TOP:Gravity.LEFT));
        if(vertical())p.topMargin=Math.round(travel()*pos);else p.leftMargin=Math.round(travel()*pos);
        handle.setLayoutParams(p);
        if(android.os.Build.VERSION.SDK_INT>=29)post(()->{
            Rect r=new Rect();handle.getHitRect(r);r.inset(-dp(6),-dp(6));
            setSystemGestureExclusionRects(handle.isShown()?java.util.Collections.singletonList(r):java.util.Collections.emptyList());
        });
    }
    final Rect visible=new Rect();
    final int[] location=new int[2];
    final android.view.ViewTreeObserver.OnGlobalLayoutListener keyboard=()->adjustKeyboard();
    void adjustKeyboard(){
        getWindowVisibleDisplayFrame(visible);getLocationOnScreen(location);
        int overlap=Math.max(0,location[1]+getHeight()-visible.bottom);
        int inset=overlap>dp(80)&&overlap<getHeight()?overlap:0;
        if(getPaddingBottom()!=inset)setPadding(0,0,0,inset);
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();getViewTreeObserver().addOnGlobalLayoutListener(keyboard);}
    @Override protected void onDetachedFromWindow(){getViewTreeObserver().removeOnGlobalLayoutListener(keyboard);removeCallbacks(timeout);super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){super.onSizeChanged(w,h,oldW,oldH);place();}
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        float px=e.getX(),py=e.getY();
        if(action==MotionEvent.ACTION_DOWN){
            removeCallbacks(timeout);
            x=px;y=py;start=pos;dragging=false;
            float d=edge==0?getHeight()-getPaddingBottom()-y:edge==1?y:edge==2?x:getWidth()-x;
            tracking=!shown&&d<=dp(28);
            Rect r=new Rect();handle.getHitRect(r);r.inset(-dp(6),-dp(6));
            dragging=tracking&&grip&&r.contains((int)x,(int)y);
        }
        if(dragging){
            float delta=vertical()?py-y:px-x;
            if(action==MotionEvent.ACTION_MOVE){
                pos=Math.max(0,Math.min(1,start+delta/travel()));place();
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                dragging=tracking=false;
                prefs.edit().putFloat("pos"+edge,pos).apply();
                if(action==MotionEvent.ACTION_UP&&Math.abs(delta)<dp(7))handle.performClick();
            }
            return true;
        }
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)schedule();
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        if(tracking&&e.getActionMasked()==MotionEvent.ACTION_MOVE){
            float dx=e.getX()-x,dy=e.getY()-y;
            float inward=edge==0?-dy:edge==1?dy:edge==2?dx:-dx;
            if(inward>dp(22)&&inward>Math.abs(vertical()?dy:dx)*1.25){
                tracking=false;display(true);return true;
            }
        }
        return false;
    }
    @Override public void requestDisallowInterceptTouchEvent(boolean disallow){
        if(!tracking||!disallow)super.requestDisallowInterceptTouchEvent(disallow);
    }
    @Override public boolean onTouchEvent(MotionEvent e){return true;}
    void settings(){
        removeCallbacks(timeout);
        ShellMenu menu=new ShellMenu(host);
        android.content.Context themed=menu.getContext();
        LinearLayout box=new LinearLayout(themed);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(8),dp(20),dp(4));
        RadioGroup options=new RadioGroup(themed);
        for(int i=0;i<4;i++){
            RadioButton b=new RadioButton(themed);b.setText(edges[i]);b.setId(100+i);options.addView(b);
            b.setOnClickListener(v->{
                long now=android.os.SystemClock.elapsedRealtime();
                if(now-lastTap>600||v.getId()!=103)taps=0;
                lastTap=now;
                if(v.getId()==103&&++taps==8){taps=0;ShellMenu.unlock(host);}
            });
        }
        options.check(100+edge);box.addView(options);
        EditText hex=new EditText(themed);
        hex.setSingleLine();hex.setHint("#RRGGBB");
        hex.setText(String.format(java.util.Locale.ROOT,"#%06X",ShellMenu.color(host)&0xffffff));
        TextView preview=new TextView(themed);preview.setPadding(dp(12),dp(12),dp(12),dp(12));
        int[] chosen={ShellMenu.color(host)};
        Runnable update=()->{
            String value=hex.getText().toString().trim();
            if(!value.matches("#?[0-9a-fA-F]{6}")){
                hex.setError("Use six hex digits, such as #243449");
                chosen[0]=0;return;
            }
            hex.setError(null);
            chosen[0]=Color.parseColor(value.startsWith("#")?value:"#"+value);
            preview.setText("Dock and menu color");
            preview.setBackgroundColor(chosen[0]);preview.setTextColor(ShellMenu.ink(chosen[0]));
        };
        hex.addTextChangedListener(new android.text.TextWatcher(){
            public void afterTextChanged(android.text.Editable e){update.run();}
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
        });
        update.run();box.addView(preview);box.addView(hex);
        LinearLayout swatches=new LinearLayout(themed);
        for(String value:new String[]{"#181922","#254354","#513246","#215549","#FBDAD0","#ECEAF5"}){
            Button swatch=new Button(themed);
            swatch.setContentDescription("Use "+value);
            swatch.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor(value)));
            swatch.setOnClickListener(v->hex.setText(value));
            swatches.addView(swatch,new LinearLayout.LayoutParams(0,dp(44),1));
        }
        box.addView(swatches);
        Button reset=new Button(themed);reset.setText("Default color");reset.setOnClickListener(v->hex.setText("#181922"));box.addView(reset);
        CheckBox hide=new CheckBox(themed),tab=new CheckBox(themed);
        hide.setText("Hide after inactivity");hide.setChecked(auto);
        tab.setText("Show draggable handle");tab.setChecked(grip);tab.setEnabled(auto);
        hide.setOnCheckedChangeListener((v,on)->tab.setEnabled(on));
        box.addView(hide);box.addView(tab);
        TextView tip=new TextView(themed);tip.setText("Swipe inward from the docked edge to reveal the controls. Tap the handle to open or drag it along the edge.");
        box.addView(tip);
        SharedPreferences app=host.getSharedPreferences("app",0);
        CheckBox skip=new CheckBox(themed);skip.setText("Skip updates on startup");
        skip.setChecked(app.getBoolean("skip",false));
        skip.setOnCheckedChangeListener((button,on)->{
            if(on)new ShellMenu(host).setTitle("Stop automatic updates?")
                .setMessage("Skipping updates can leave Marinara exposed to security vulnerabilities, bugs and compatibility problems. Enable this only if you understand the risks. Your installed engine and local changes will be kept.")
                .setPositiveButton("Skip updates",null).setNegativeButton("Keep updating",(d,w)->skip.setChecked(false))
                .setOnCancelListener(d->skip.setChecked(false)).show();
        });
        box.addView(skip);
        CheckBox installer=new CheckBox(themed);
        installer.setText("Allow Pastina to download and open APK updates");
        installer.setChecked(app.getBoolean("inAppUpdates",false));
        box.addView(installer);
        CheckBox autoApk=new CheckBox(themed);
        autoApk.setText("Automatically download Pastina APK updates");
        autoApk.setChecked(app.getBoolean("autoDownloadPastina",false));
        autoApk.setEnabled(installer.isChecked());
        installer.setOnCheckedChangeListener((v,on)->{autoApk.setEnabled(on);if(!on)autoApk.setChecked(false);});
        box.addView(autoApk);
        TextView appUpdateHint=new TextView(themed);
        appUpdateHint.setText("Android still asks before installing. Downloaded updates are checked against their release checksum and the installed signing key.");
        box.addView(appUpdateHint);
        Button checkApk=new Button(themed);checkApk.setText("Check for Pastina updates");
        checkApk.setOnClickListener(v->host.appUpdates.checkNow());box.addView(checkApk);
        TextView hint=new TextView(themed);
        hint.setText("Normal startup checks stable releases. A new Marinara release replaces engine edits and can download several hundred MB. Changes apply next time the server starts.");
        box.addView(hint);
        ScrollView sc=new ScrollView(themed);sc.addView(box);
        AlertDialog settingsDialog=menu.setTitle("Utility dock").setView(sc)
          .setPositiveButton("Apply",null).setNeutralButton("App permissions",(d,w)->host.access.settings(false))
          .setNegativeButton("Cancel",null).setOnDismissListener(d->schedule()).show();
        settingsDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
              if(chosen[0]==0){hex.requestFocus();return;}
              app.edit().putBoolean("skip",skip.isChecked()).putBoolean("inAppUpdates",installer.isChecked()).putBoolean("autoDownloadPastina",installer.isChecked()&&autoApk.isChecked()).apply();
              prefs.edit().putInt("color",chosen[0]).putInt("edge",options.getCheckedRadioButtonId()-100).putBoolean("auto",hide.isChecked()).putBoolean("grip",tab.isChecked()).apply();load();
              settingsDialog.dismiss();
          });
    }
    final class Glyph extends View{
        final int id;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(int i){super(host);id=i;setClickable(true);setBackgroundResource(android.R.drawable.list_selector_background);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float scale=dp(21)/24f;
            c.translate(getWidth()/2f-12*scale,getHeight()/2f-12*scale);c.scale(scale,scale);
            boolean active=id<5&&host.access.enabled(id);
            int color=ShellMenu.color(host);
            p.setColor(active?(Color.luminance(color)>.18?0xff003b33:0xff8cffe4):ShellMenu.ink(color));p.setStrokeWidth(1.8f);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
            if(id==0){
                c.drawLines(new float[]{7,6,1,12,1,12,7,18,17,6,23,12,23,12,17,18,14,3,10,21},p);
            }else if(id==1){
                c.drawRoundRect(9,2,15,14,3,3,p);c.drawArc(5,4,19,18,0,180,false,p);c.drawLine(12,18,12,22,p);c.drawLine(9,22,15,22,p);
            }else if(id==2){
                Path path=new Path();path.moveTo(2,6);path.lineTo(7,6);path.lineTo(9,3);path.lineTo(15,3);path.lineTo(17,6);path.lineTo(22,6);path.lineTo(22,20);path.lineTo(2,20);path.close();c.drawPath(path,p);c.drawCircle(12,13,4,p);
            }else if(id==3){
                Path path=new Path();path.moveTo(3,18);path.cubicTo(8,14,2,4,12,4);path.cubicTo(22,4,16,14,21,18);path.close();c.drawPath(path,p);c.drawLine(12,2,12,4,p);c.drawArc(10,18,14,22,10,160,false,p);
            }else if(id==4){
                c.drawRoundRect(2,3,22,18,2,2,p);c.drawLines(new float[]{8,21,16,21,12,7,12,14,8,11,12,7,12,7,16,11},p);
            }else{
                for(int i=0;i<3;i++){int y=5+i*7,k=i==1?15:8;c.drawLine(3,y,k-2,y,p);c.drawCircle(k,y,2,p);c.drawLine(k+2,y,21,y,p);}
            }
            if(active){p.setStyle(Paint.Style.FILL);c.drawCircle(12,29,1.6f,p);}
        }
    }
}
