package com.appdevmanwill.ntkrecorder;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.os.*;
import android.text.InputFilter;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int ASK_MIC=7,SAVE_FILE=12;
    private static final int FILL=-1,WRAP=-2;
    private int bg,card,well,edge,ink,muted,accent,accentText,action,actionText;
    private AudioManager audio;
    private AudioDeviceInfo chosen;
    private android.content.SharedPreferences prefs;
    private File folder,latestRaw,latestClean,pendingExport;
    private Capture current;
    private MediaPlayer player;
    private boolean settings=false,mini=false,cleanup=true,quiet=false,askingMic=false,ending=false;
    private boolean dark; private int theme=0,gain=100,silence=0,signal=0;
    private long frames=0; private double learned=50; private String route="Default microphone",takeName="Voice take";
    private String message="Ready. Tap Record to start.";
    private TextView clock,stage,status,routeText,gainText,meterText;
    private ProgressBar meter;
    private Button record,pause,stop,miniBtn,cleanBtn,rawSave,cleanSave,play,style,files;
    private ScrollView scroll;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("recorder-appearance",MODE_PRIVATE);
        theme=prefs.getInt("theme",0);
        folder=new File(getFilesDir(),"takes");
        if(!folder.isDirectory()&&!folder.mkdirs())message="Could not create local recording storage.";
        audio=(AudioManager)getSystemService(AUDIO_SERVICE);
        recoverFiles();
        if(state!=null){String n=state.getString("pending",null);if(n!=null&&n.equals(new File(n).getName())){File f=new File(folder,n);if(f.isFile())pendingExport=f;}}
        layout();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private int c(String v){return Color.parseColor(v);}
    private void palette(){
        dark=theme==2||(theme==0&&(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        bg=c(dark?"#11142a":"#edf1fc");card=c(dark?"#1d2543":"#f8f9ff");well=c(dark?"#151e39":"#e7ecfa");edge=c(dark?"#414d75":"#c7cde3");ink=c(dark?"#f8f5ff":"#172454");muted=c(dark?"#bac4e2":"#4d5b7a");accent=c(dark?"#ebcc81":"#2553c5");accentText=c(dark?"#271e11":"#ffffff");action=c(dark?"#7960ca":"#254bbe");actionText=Color.WHITE;
    }
    private GradientDrawable box(int fill,int border,int radius){
        GradientDrawable x=new GradientDrawable();x.setColor(fill);x.setCornerRadius(dp(radius));if(border!=0)x.setStroke(dp(1),border);return x;
    }
    private LinearLayout stack(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private Button button(String name,int style,View.OnClickListener click){
        Button b=new Button(this);b.setAllCaps(false);b.setText(name);b.setTextSize(14);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(8),dp(4),dp(8),dp(4));
        b.setTextColor(style==2?actionText:style==1?accentText:ink);
        b.setBackground(box(style==2?action:style==1?accent:well,style==0?edge:0,9));b.setOnClickListener(click);return b;
    }
    private void add(LinearLayout l,View v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(FILL,WRAP);p.topMargin=dp(top);l.addView(v,p);
    }
    private void pair(LinearLayout l,int top,View... vs){
        LinearLayout r=row();for(int i=0;i<vs.length;i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,WRAP,1);if(i>0)p.leftMargin=dp(7);r.addView(vs[i],p);}add(l,r,top);
    }
    private LinearLayout panel(int color){LinearLayout l=stack();l.setBackground(box(color,edge,16));l.setPadding(dp(13),dp(12),dp(13),dp(12));return l;}
    private static void avail(Button b,boolean enabled){if(b!=null){b.setEnabled(enabled);b.setAlpha(enabled?1f:.46f);}}
    private void layout(){
        palette();scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);scroll.setOnApplyWindowInsetsListener((v,w)->{android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return w;});}
        else{getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);}

        LinearLayout outer=stack();outer.setPadding(dp(14),dp(8),dp(14),dp(18));scroll.addView(outer,new ScrollView.LayoutParams(FILL,WRAP));setContentView(scroll);
        if(Build.VERSION.SDK_INT>=30)scroll.post(()->{WindowInsetsController ctl=scroll.getWindowInsetsController();if(ctl!=null){int bars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;ctl.setSystemBarsAppearance(dark?0:bars,bars);}});
        if(!mini){
            LinearLayout bar=row();TextView brand=text("NTK RECORDER",16,ink,true);brand.setLetterSpacing(.06f);bar.addView(brand,new LinearLayout.LayoutParams(0,WRAP,1));
            Button s=button(settings?"Back to Record":"Settings",settings?1:0,v->{settings=!settings;layout();});bar.addView(s);add(outer,bar,0);
        }
        LinearLayout desk=panel(card);
        stage=text("STANDBY",13,muted,true);add(desk,stage,0);
        clock=text("00:00:00",mini?41:50,ink,true);clock.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);clock.setSingleLine();add(desk,clock,1);
        LinearLayout g=panel(well);LinearLayout marks=row();TextView title=text("LIVE INPUT LEVEL",12,muted,true);marks.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        meterText=text("−∞ dBFS",12,muted,false);marks.addView(meterText);add(g,marks,0);
        meter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);meter.setMax(100);meter.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));meter.setContentDescription("Audio signal level");add(g,meter,5);
        TextView scale=text("−60        −48        −36        −24        −12        0",10,muted,false);scale.setGravity(Gravity.CENTER);add(g,scale,1);add(desk,g,7);add(outer,desk,8);
        record=button("Record",2,v->request(Capture.Mode.MIC));pause=button("Pause",0,v->{if(current!=null&&!ending){current.manualPause=!(current.manualPause||quiet);if(quiet)tell("Auto silence is enabled. Recording resumes when the input returns.");else tell(current.manualPause?"Paused. Tap Resume or Stop and save.":"Recording locally.");update();}});
        stop=button("Stop and save",2,v->stopNow("Finishing your WAV files…"));pair(outer,8,record,pause,stop);
        LinearLayout lower=panel(card);status=text(message,14,ink,false);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(lower,status,0);
        routeText=text(route,12,muted,false);add(lower,routeText,4);
        if(settings&&!mini)settingsControls(lower);
        else if(!mini){
            gainText=text("Recording level "+gain+"%",14,ink,true);add(lower,gainText,12);
            SeekBar slider=new SeekBar(this);slider.setMax(175);slider.setProgress(gain);slider.setContentDescription("Recording level");slider.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));slider.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));add(lower,slider,2);
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int n,boolean byUser){gain=n;if(current!=null)current.gain=n;if(gainText!=null)gainText.setText("Recording level "+n+"%");}});
            cleanBtn=makeCleanup();
            pair(lower,6,cleanBtn,button("Audio options",0,v->{settings=true;layout();}));
            TextView limited=text("Android preview: WAV only. Headphone monitoring and background capture are not available.",12,muted,false);add(lower,limited,9);
        }else{cleanBtn=makeCleanup();add(lower,cleanBtn,7);}
        if(latestRaw!=null&&!settings&&!mini){
            play=button("Play latest take",0,v->playFile(latestClean!=null?latestClean:latestRaw));add(lower,play,8);
            rawSave=button("Export original WAV",0,v->export(latestRaw));cleanSave=latestClean!=null?button("Export cleaned WAV",0,v->export(latestClean)):null;
            if(cleanSave!=null)pair(lower,7,rawSave,cleanSave);else add(lower,rawSave,7);
        }else{play=rawSave=cleanSave=null;}
        add(outer,lower,8);
        files=button("Recording files",0,v->browse());miniBtn=button(mini?"Expand":"Mini mode",0,v->{mini=!mini;settings=false;layout();});
        pair(outer,8,files,miniBtn);
        if(!mini){TextView foot=text("Audio stays on this device. Keep the desk open during a take; leaving it saves the audio captured so far.",12,muted,false);add(outer,foot,11);}
        update();
    }
    private Button makeCleanup(){
        return button("Live cleanup: "+(cleanup?"On":"Off"),cleanup?1:0,v->{cleanup=!cleanup;if(current!=null)current.cleanup=cleanup;Button b=(Button)v;b.setText("Live cleanup: "+(cleanup?"On":"Off"));b.setBackground(box(cleanup?accent:well,cleanup?0:edge,9));b.setTextColor(cleanup?accentText:ink);});
    }
    private void settingsControls(LinearLayout l){
        Button device=button("Input: "+(chosen==null?"Android default":chosen.getProductName()),0,v->selectInput());device.setEnabled(current==null);add(l,device,9);
        TextView label=text("Take name",13,ink,true);add(l,label,8);EditText name=new EditText(this);name.setText(takeName);name.setTextColor(ink);name.setSingleLine(true);name.setTextSize(15);name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});name.setEnabled(current==null);name.setId(View.generateViewId());label.setLabelFor(name.getId());add(l,name,0);
        name.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int a,int b,int c){takeName=s.toString();}public void afterTextChanged(android.text.Editable e){}});
        style=button("Theme: "+(theme==0?"System":theme==1?"Light":"Dark"),0,v->{theme=(theme+1)%3;prefs.edit().putInt("theme",theme).apply();layout();});cleanBtn=makeCleanup();pair(l,7,style,cleanBtn);
        Button hush=button(silence==0?"Auto silence: Off":"Auto silence: "+silence+" s",0,v->{silence=silence==0?3:silence==3?6:0;((Button)v).setText(silence==0?"Auto silence: Off":"Auto silence: "+silence+" s");});
        Button learn=button("Learn generator hum",0,v->request(Capture.Mode.LEARN));Button demo=button("Record test tone",0,v->request(Capture.Mode.DEMO));for(Button b:new Button[]{hush,learn,demo})avail(b,current==null);
        pair(l,7,hush,learn);add(l,demo,7);
        add(l,text("The test tone uses no microphone. A learned hum profile is kept for the selected input while this app is open.",12,muted,false),7);
    }
    private void selectInput(){
        AudioDeviceInfo[] ins=audio.getDevices(AudioManager.GET_DEVICES_INPUTS);ArrayList<AudioDeviceInfo> usable=new ArrayList<>();
        ArrayList<String> names=new ArrayList<>();names.add("Android default");
        for(AudioDeviceInfo i:ins)if(i.isSource()&&i.getType()!=AudioDeviceInfo.TYPE_REMOTE_SUBMIX&&i.getType()!=AudioDeviceInfo.TYPE_TELEPHONY){usable.add(i);names.add(i.getProductName().toString()+" · "+i.getId());}
        new AlertDialog.Builder(this).setTitle("Choose an audio input").setItems(names.toArray(new String[0]),(d,n)->{chosen=n==0?null:usable.get(n-1);learned=50;route=chosen==null?"Default microphone":"Selected: "+chosen.getProductName();tell("Input selected. Learn hum again if needed.");layout();}).setNegativeButton("Cancel",null).show();
    }
    private void tell(String s){message=s;if(status!=null)status.setText(s);}
    private void update(){
        if(clock==null)return;long s=frames/Capture.RATE;
        clock.setText(String.format(Locale.ROOT,"%02d:%02d:%02d",s/3600,s%3600/60,s%60));
        boolean running=current!=null,learn=running&&current.mode==Capture.Mode.LEARN;
        stage.setText(ending?"SAVING":learn?"LEARNING":!running?(latestRaw!=null?"SAVED":"STANDBY"):current.manualPause||quiet?"PAUSED":"RECORDING");
        routeText.setText(route);
        if(running&&!learn&&!current.manualPause){int level=signal==0?0:(int)Math.max(0,Math.min(100,(20*Math.log10(signal/32768.0)+60)*100/60));
         meter.setProgress(level);meterText.setText(signal>=32700?"CLIPPING":level<=0?"−∞ dBFS":String.format(Locale.ROOT,"%.0f dBFS",20*Math.log10(signal/32768.0)));}
        else{meter.setProgress(0);meterText.setText("−∞ dBFS");}
        avail(record,!running&&!askingMic);avail(stop,running&&!ending);avail(pause,running&&!learn&&!ending&&!quiet);
        pause.setText(quiet?"Auto paused":running&&current.manualPause?"Resume":"Pause");
        avail(files,!running);avail(play,!running);avail(rawSave,!running);avail(cleanSave,!running);
    }
    private Capture.Mode requested;
    private void request(Capture.Mode mode){
        if(current!=null||askingMic)return;
        if(mode!=Capture.Mode.DEMO&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requested=mode;askingMic=true;update();requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},ASK_MIC);return;
        }
        start(mode);
    }
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] grants){
        super.onRequestPermissionsResult(req,perms,grants);if(req!=ASK_MIC)return;askingMic=false;
        if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED&&requested!=null)start(requested);
        else{tell("Microphone permission wasn’t granted. You can still use the test tone in Settings.");update();}
        requested=null;
    }
    private String nextName(){
        String base=takeName.trim().replaceAll("[^\\p{L}\\p{N} ._-]","_").replaceAll("^[. ]+|[. ]+$","");
        if(base.isEmpty())base="Voice take";if(base.length()>42)base=base.substring(0,42);
        return base+" - "+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+"-"+UUID.randomUUID().toString().substring(0,6);
    }
    private void start(Capture.Mode mode){
        releasePlayer();boolean unprocessed="true".equalsIgnoreCase(audio.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED));
        frames=0;signal=0;quiet=false;ending=false;
        Capture task=new Capture(mode,folder,nextName(),chosen,unprocessed,learned,cleanup,gain,silence,new Capture.Sink(){
            public void level(long count,int peak,boolean auto,String device){runOnUiThread(()->{
                if(current==null||isDestroyed())return;frames=count;signal=peak;route=device;
                if(auto!=quiet){quiet=auto;tell(auto?"Paused for silence. Sound will resume the take.":"Recording locally.");}
                update();
            });}
            public void done(File raw,File clean,double hz,String issue){runOnUiThread(()->{
                if(isDestroyed())return;current=null;ending=false;quiet=false;
                if(mode==Capture.Mode.LEARN){if(Double.isFinite(hz)){learned=hz;tell(String.format(Locale.ROOT,"Hum profile ready: %.2f Hz. No calibration audio was saved.",hz));}
                  else tell(issue!=null?issue:"No clear hum found. The existing setting remains available.");}
                else if(raw!=null){latestRaw=raw;latestClean=clean;settings=false;tell(issue!=null?issue:clean!=null?"Original and cleaned WAV saved.":"Original WAV saved.");}
                else tell(issue!=null?issue:"No audio was captured.");
                layout();
            });}
        });
        current=task;tell(mode==Capture.Mode.LEARN?"Learning hum. Keep the input quiet except for the generator.":mode==Capture.Mode.DEMO?"Recording a test tone. Microphone is not used.":"Recording locally. Keep the app open.");
        layout();task.start();
    }
    private void stopNow(String text){if(current!=null&&!ending){ending=true;current.stop();tell(text);update();}}
    @Override protected void onStop(){super.onStop();stopNow("Leaving the app. Saving any captured audio.");releasePlayer();}
    @Override protected void onDestroy(){if(current!=null)current.stop();releasePlayer();super.onDestroy();}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);layout();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(pendingExport!=null)b.putString("pending",pendingExport.getName());}
    private void recoverFiles(){
        File[] list=folder.listFiles((d,n)->n.endsWith(".wav.part"));if(list==null)return;int recovered=0;
        for(File p:list)try{if(AudioCore.repair(p)){String n=p.getName();File f=new File(folder,n.substring(0,n.length()-9)+" - Recovered.wav");if(!f.exists()&&p.renameTo(f))recovered++;}}catch(IOException ignored){}
        if(recovered>0)message="Recovered "+recovered+" interrupted WAV "+(recovered==1?"file.":"files.");
    }
    private void browse(){
        if(current!=null)return;
        File[] choices=folder.listFiles((d,n)->n.endsWith(".wav"));if(choices==null||choices.length==0){tell("No saved files yet. Try a test tone in Settings.");return;}
        Arrays.sort(choices,(a,b)->Long.compare(b.lastModified(),a.lastModified()));String[] names=Arrays.stream(choices).map(File::getName).toArray(String[]::new);
        new AlertDialog.Builder(this).setTitle("Recording files").setItems(names,(d,i)->{
            File x=choices[i];new AlertDialog.Builder(this).setTitle(x.getName()).setItems(new String[]{"Play recording","Export WAV"},(dialog,n)->{if(n==0)playFile(x);else export(x);}).setNegativeButton("Close",null).show();}).setNegativeButton("Close",null).show();
    }
    private void releasePlayer(){if(player!=null){player.release();player=null;}}
    private void playFile(File f){
        if(f==null||current!=null)return;
        if(player!=null){releasePlayer();tell("Playback stopped.");return;}
        try{MediaPlayer p=new MediaPlayer();player=p;p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setDataSource(f.getAbsolutePath());p.setOnPreparedListener(m->{if(player==m){m.start();tell("Playing "+f.getName()+" · tap Play again to stop.");}});p.setOnCompletionListener(m->{if(player==m){releasePlayer();tell("Playback ended.");}});p.setOnErrorListener((m,a,b)->{if(player==m){releasePlayer();tell("Android could not play this file.");}return true;});p.prepareAsync();}
        catch(Exception x){releasePlayer();tell("Could not play that recording.");}
    }
    private void export(File f){
        if(f==null||current!=null)return;releasePlayer();pendingExport=f;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/wav").putExtra(Intent.EXTRA_TITLE,f.getName());
        try{startActivityForResult(i,SAVE_FILE);}catch(Exception x){pendingExport=null;tell("No Android file picker was available.");}
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);if(req!=SAVE_FILE)return;File f=pendingExport;pendingExport=null;
        if(res!=RESULT_OK||data==null||data.getData()==null||f==null)return;
        android.net.Uri dest=data.getData();
        new Thread(()->{boolean good;try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(dest,"w")){if(out==null)throw new IOException("No output");byte[] tmp=new byte[32768];int n;while((n=in.read(tmp))>=0){if(n>0)out.write(tmp,0,n);}out.flush();good=true;}catch(Exception ex){good=false;}
          final boolean pass=good;runOnUiThread(()->{if(!isDestroyed())tell(pass?"WAV exported to the location you chose.":"Export did not finish. The original is still in Recording files.");});}).start();
    }
}


