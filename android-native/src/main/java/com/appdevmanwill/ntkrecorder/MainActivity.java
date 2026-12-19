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
    private static final int ASK_MIC=7,OPEN_FOLDER=12;
    private static final int FILL=-1,WRAP=-2;
    private int bg,card,well,edge,ink,muted,accent,accentText,action,actionText;
    private AudioManager audio;
    private AudioDeviceInfo chosen;
    private android.content.SharedPreferences prefs;
    private File folder; private PhoneTakes.Entry latestRaw,latestClean;
    private boolean fileDesk; private int filesLimit=30; private TextView filesStatus; private String filesMessage="";
    private Capture current;
    private MediaPlayer player;
    private boolean settings=false,mini=false,cleanup=true,quiet=false,askingMic=false,ending=false;
    private boolean dark; private int theme=0,gain=100,silence=0,signal=0;
    private long frames=0; private double learned=50; private String route="Default microphone",takeName="Voice take";
    private String message="Ready. Tap Record to start.";
    private TextView clock,stage,status,routeText,gainText,meterText;
    private ProgressBar meter;
    private Button record,pause,stop,miniBtn,cleanBtn,play,style,files,liveCopy;
    private ScrollView scroll;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("recorder-appearance",MODE_PRIVATE);
        theme=prefs.getInt("theme",0);
        folder=new File(getFilesDir(),"takes");
        if(!folder.isDirectory()&&!folder.mkdirs())message="Could not create local recording storage.";
        audio=(AudioManager)getSystemService(AUDIO_SERVICE);
        recoverFiles();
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
    private void layout(){if(fileDesk){showFiles();return;}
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
        liveCopy=button("Save live copy",0,v->takeLiveCopy());add(outer,liveCopy,0);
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
}else{play=null;}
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
        avail(files,!running);avail(play,!running);avail(liveCopy,running&&!learn&&!ending&&frames>0&&!current.snapshotBusy);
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
            public void copied(File file,String warning){
                PhoneTakes.Entry copy=null;String note=warning;
                if(file!=null&&warning==null){
                    try{copy=PhoneTakes.save(MainActivity.this,file,null).raw;}catch(IOException e){copy=new PhoneTakes.Entry(file);note="Live copy kept in Recorder storage.";}
                }
                final String resultNote=note;final PhoneTakes.Entry saved=copy;
                runOnUiThread(()->{if(!isDestroyed()){tell(resultNote!=null?resultNote:saved!=null?(saved.shared()?"Live copy saved to Music / NTK Recorder.":"Live copy saved in Recording files."):"No live copy available.");update();}});
            }
            public void done(File raw,File clean,double hz,String issue){
                PhoneTakes.Pair result=null;String detail=issue;
                if(raw!=null){
                    try{result=PhoneTakes.save(MainActivity.this,raw,clean);}catch(IOException e){result=new PhoneTakes.Pair(new PhoneTakes.Entry(raw),clean==null?null:new PhoneTakes.Entry(clean));detail=issue==null?"Phone folder unavailable. WAV saved in Recorder storage.":issue+" WAV kept in Recorder storage.";}
                }
                final PhoneTakes.Pair saved=result;final String warning=detail;
                runOnUiThread(()->{
                if(isDestroyed())return;current=null;ending=false;quiet=false;
                if(mode==Capture.Mode.LEARN){if(Double.isFinite(hz)){learned=hz;tell(String.format(Locale.ROOT,"Hum profile ready: %.2f Hz. No calibration audio was saved.",hz));}
                  else tell(warning!=null?warning:"No clear hum found. The existing setting remains available.");}
                else if(saved!=null){latestRaw=saved.raw;latestClean=saved.clean;settings=false;String at=latestRaw.shared()?" Music / NTK Recorder.":" Recorder storage.";tell(warning!=null?warning:(latestClean!=null?"Original and cleaned WAV saved in":"Original WAV saved in")+at);}
                else tell(warning!=null?warning:"No audio was captured.");
                layout();
            });}
        });
        current=task;tell(mode==Capture.Mode.LEARN?"Learning hum. Keep the input quiet except for the generator.":mode==Capture.Mode.DEMO?"Recording a test tone. Microphone is not used.":"Recording locally. Keep the app open.");
        layout();task.start();
    }
    private void takeLiveCopy(){if(current!=null&&current.requestCopy()){tell("Saving a snapshot. The full take is still recording.");update();}}
    private void stopNow(String text){if(current!=null&&!ending){ending=true;current.stop();tell(text);update();}}
    @Override protected void onStop(){super.onStop();stopNow("Leaving the app. Saving any captured audio.");releasePlayer();}
    @Override protected void onDestroy(){if(current!=null)current.stop();releasePlayer();super.onDestroy();}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);layout();}
    private void recoverFiles(){
        File[] list=folder.listFiles((d,n)->n.endsWith(".wav.part"));if(list==null)return;int recovered=0;
        for(File p:list)try{if(AudioCore.repair(p)){String n=p.getName();File f=new File(folder,n.substring(0,n.length()-9)+" - Recovered.wav");if(!f.exists()&&p.renameTo(f))recovered++;}}catch(IOException ignored){}
        if(recovered>0)message="Recovered "+recovered+" interrupted WAV "+(recovered==1?"file.":"files.");
    }
    private void browse(){
        if(current!=null)return;
        releasePlayer();fileDesk=true;filesMessage="";showFiles();
    }
    @Override public void onBackPressed(){
        if(fileDesk){fileDesk=false;layout();}
        else super.onBackPressed();
    }
    private void filesFeedback(String s){filesMessage=s;if(fileDesk&&filesStatus!=null)filesStatus.setText(s);else tell(s);}
    private void showFiles(){
        palette();ScrollView screen=new ScrollView(this);screen.setFillViewport(true);screen.setBackgroundColor(bg);
        if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);screen.setOnApplyWindowInsetsListener((v,w)->{android.graphics.Insets in=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(in.left,in.top,in.right,in.bottom);return w;});}
        LinearLayout page=stack();page.setPadding(dp(14),dp(8),dp(14),dp(18));screen.addView(page,new ScrollView.LayoutParams(FILL,WRAP));setContentView(screen);
        if(Build.VERSION.SDK_INT>=30)screen.post(()->{WindowInsetsController ctl=screen.getWindowInsetsController();if(ctl!=null){int bars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;ctl.setSystemBarsAppearance(dark?0:bars,bars);}});
        add(page,button("Back to Recorder",0,v->{releasePlayer();fileDesk=false;layout();}),4);
        add(page,text("Recording files",28,ink,true),12);
        LinearLayout locations=panel(card);
        add(locations,text(PhoneTakes.available()?"Phone storage › Music › NTK Recorder":"Recorder storage · this phone",15,ink,true),0);
        add(locations,text(PhoneTakes.available()?"New takes save here automatically. Older or recovered takes marked Recorder storage are managed here too.":"This Android version keeps takes inside Recorder. Use the controls below to play, check, rename or delete them.",13,muted,false),4);
        if(PhoneTakes.available())add(locations,button("Open phone folder",0,v->openPhoneFolder()),7);
        add(page,locations,7);filesStatus=text(filesMessage,13,ink,false);filesStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(page,filesStatus,6);
        List<PhoneTakes.Entry> items=PhoneTakes.list(this,folder);
        if(items.isEmpty()){add(page,text("No recordings yet.",15,muted,false),8);return;}
        int count=Math.min(items.size(),filesLimit);
        for(int n=0;n<count;n++){
            PhoneTakes.Entry f=items.get(n);LinearLayout item=panel(card);add(item,text(f.name,15,ink,true),0);
            String details=(f.shared()?"Phone folder":"Recorder storage")+" · "+String.format(Locale.getDefault(),"%.1f KB",f.bytes/1024.0)+" · "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new Date(f.updated));
            add(item,text(details,12,muted,false),3);
            Button p=button("Play",1,v->playFile(f));p.setContentDescription("Play "+f.name);
            Button m=button("Manage",0,v->fileActions(f));m.setContentDescription("Manage "+f.name);
            pair(item,7,p,m);add(page,item,8);
        }
        if(count<items.size())add(page,button("Show more recordings",0,v->{filesLimit+=30;showFiles();}),9);
    }
    private void openPhoneFolder(){
        android.net.Uri dir=android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:Music/NTK Recorder");
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*").putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,dir);
        try{startActivityForResult(pick,OPEN_FOLDER);}catch(Exception x){filesFeedback("Manage takes here, or open Music / NTK Recorder in Android Files.");}
    }
    private void fileActions(PhoneTakes.Entry f){
        String[] options={"Play recording","Rename","Delete"};
        new AlertDialog.Builder(this).setTitle(f.name).setItems(options,(d,n)->{if(n==0)playFile(f);else if(n==1)renameTake(f);else confirmDelete(f);}).setNegativeButton("Close",null).show();
    }
    private void renameTake(PhoneTakes.Entry f){
        EditText field=new EditText(this);field.setSingleLine(true);field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});
        field.setText(f.name.substring(0,f.name.length()-4));field.setSelectAllOnFocus(true);field.setContentDescription("New recording name");
        LinearLayout inset=stack();inset.setPadding(dp(18),dp(4),dp(18),dp(6));inset.addView(field);
        AlertDialog modal=new AlertDialog.Builder(this).setTitle("Rename recording").setView(inset).setNegativeButton("Cancel",null).setPositiveButton("Rename",null).create();
        modal.setOnShowListener(z->{modal.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            String n=field.getText().toString().trim();if(n.toLowerCase(Locale.ROOT).endsWith(".wav"))n=n.substring(0,n.length()-4).trim();
            if(n.isEmpty()||n.startsWith(".")||n.indexOf('/')>=0||n.indexOf((char)92)>=0||n.chars().anyMatch(c->c<32)){field.setError("Enter a name without slashes.");return;}
            if((n+".wav").equals(f.name)){modal.dismiss();return;}
            releasePlayer();
            try{
                PhoneTakes.Entry saved=PhoneTakes.rename(this,folder,f,n+".wav");
                if(f.same(latestRaw))latestRaw=saved;if(f.same(latestClean))latestClean=saved;
                modal.dismiss();filesFeedback("Renamed to "+saved.name+".");showFiles();
            }catch(Exception e){field.setError(e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Could not rename this recording.");}
        });field.requestFocus();});
        modal.show();
    }
    private void confirmDelete(PhoneTakes.Entry f){
        new AlertDialog.Builder(this).setTitle("Delete this recording?")
          .setMessage(f.name+" will be removed from "+(f.shared()?"Music / NTK Recorder":"Recorder storage")+". Other takes are not affected.")
          .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,x)->{
              releasePlayer();
              if(PhoneTakes.delete(this,folder,f)){if(f.same(latestRaw))latestRaw=null;if(f.same(latestClean))latestClean=null;filesFeedback("Recording deleted.");showFiles();}
              else filesFeedback("Could not delete the recording.");
          }).show();
    }


    private void releasePlayer(){if(player!=null){player.release();player=null;}}
    private void playFile(PhoneTakes.Entry f){if(f!=null)play(f.name,f.file,f.uri);}
    private void play(String name,File file,android.net.Uri uri){
        if(current!=null)return;
        if(player!=null){releasePlayer();filesFeedback("Playback stopped.");return;}
        try{
            MediaPlayer p=new MediaPlayer();player=p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            if(uri!=null)p.setDataSource(this,uri);else try(FileInputStream in=new FileInputStream(file)){p.setDataSource(in.getFD());}
            p.setOnPreparedListener(m->{if(player==m){m.start();filesFeedback("Playing "+name+" · tap Play again to stop.");}});
            p.setOnCompletionListener(m->{if(player==m){releasePlayer();filesFeedback("Playback ended.");}});
            p.setOnErrorListener((m,a,b)->{if(player==m){releasePlayer();filesFeedback("Could not play this file. It may have moved or been deleted.");}return true;});
            p.prepareAsync();
        }catch(Exception x){releasePlayer();filesFeedback("Could not play that recording.");}
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req==OPEN_FOLDER&&res==RESULT_OK&&data!=null&&data.getData()!=null)play("selected audio",null,data.getData());
    }
}



