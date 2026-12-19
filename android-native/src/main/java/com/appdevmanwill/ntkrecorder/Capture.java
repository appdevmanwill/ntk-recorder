package com.appdevmanwill.ntkrecorder;

import android.media.*;
import android.os.*;
import java.io.*;
import java.nio.file.Files;
import java.util.Locale;

final class Capture implements Runnable {
    static final int RATE = AudioCore.RATE, BLOCK = 960;
    enum Mode { MIC, DEMO, LEARN }
    interface Sink {
        void level(long frames,int peak,boolean quietPause,String route);
        void done(File raw,File clean,double learned,String warning);
        void copied(File file,String warning);
    }
    final Mode mode;
    final File folder;
    final String name;
    final AudioDeviceInfo input;
    final boolean unprocessed;
    final Sink sink;
    final double hum;
    final int quietSeconds;
    volatile int gain;
    volatile boolean manualPause, cleanup, stopping;
    final java.util.concurrent.atomic.AtomicBoolean snapshotRequest=new java.util.concurrent.atomic.AtomicBoolean();
    volatile boolean snapshotBusy; int snapshotNumber;
    Capture(Mode mode,File folder,String name,AudioDeviceInfo input,boolean unprocessed,double hum,boolean cleanup,int gain,int quietSeconds,Sink sink){
        this.mode=mode;this.folder=folder;this.name=name;this.input=input;this.unprocessed=unprocessed;this.hum=hum;this.cleanup=cleanup;this.gain=gain;this.quietSeconds=quietSeconds;this.sink=sink;
    }
    void start(){new Thread(this,"NTK-Recorder-Capture").start();}
    void stop(){stopping=true;}
    boolean requestCopy(){if(mode==Mode.LEARN||stopping||snapshotBusy)return false;snapshotBusy=true;snapshotRequest.set(true);return true;}
    private static File finish(AudioCore.Wav file,File path) throws IOException {
        if(file==null)return null;
        try{file.close();}catch(IOException x){throw x;}
        if(file.frames()==0){if(path.exists())path.delete();return null;}
        final File out=new File(path.getParentFile(),path.getName().substring(0,path.getName().length()-5));
        Files.move(path.toPath(),out.toPath());return out;
    }
    private void copyIfRequested(File rawPart,long frames){
        if(!snapshotRequest.getAndSet(false))return;
        if(frames<1){snapshotBusy=false;sink.copied(null,"No audio yet. Wait a moment and try again.");return;}
        final RandomAccessFile inputFile;
        try{inputFile=new RandomAccessFile(rawPart,"r");inputFile.seek(44);}
        catch(IOException x){snapshotBusy=false;sink.copied(null,"Live copy unavailable. The take is still being saved.");return;}
        final File part=new File(folder,name+" - Live "+(++snapshotNumber)+".wav.part");
        new Thread(()->{
            File result=null;String problem=null;
            try(RandomAccessFile in=inputFile){
                AudioCore.Wav snapshot=new AudioCore.Wav(part);boolean complete=false;
                try{
                    byte[] pcm=new byte[8192];short[] shorts=new short[4096];long remaining=frames;
                    while(remaining>0){
                        int n=(int)Math.min(shorts.length,remaining);in.readFully(pcm,0,n*2);
                        for(int i=0;i<n;i++)shorts[i]=(short)((pcm[i*2]&255)|((pcm[i*2+1]&255)<<8));
                        snapshot.write(shorts,n);remaining-=n;
                    }
                    complete=true;
                }finally{if(!complete)try{snapshot.close();}catch(IOException ignored){}}
                result=finish(snapshot,part);
            }catch(Exception x){problem="Live copy could not be completed. The full take was not changed.";}
            finally{snapshotBusy=false;sink.copied(result,problem);}
        },"NTK-Recorder-Live-Copy").start();
    }
    @Override public void run(){
        AudioRecord mic=null; AudioCore.Wav raw=null,clean=null;File outRaw=null,outClean=null;
        File rawPart=new File(folder,name+".wav.part"), cleanPart=new File(folder,name+" - Clean.wav.part");
        short[] in=new short[BLOCK],orig=new short[BLOCK],filtered=new short[BLOCK],learning=mode==Mode.LEARN?new short[RATE*2]:null;
        long written=0,demoStep=0,lastUpdate=0,lastCheckpoint=0,quietFrames=0,soundFrames=0;int learnedFrames=0;
        boolean autoPaused=false,usedClean=false;double learned=Double.NaN;String issue=null, route=mode==Mode.DEMO?"Local test tone":"Default microphone";
        final AudioCore filter=new AudioCore(hum);
        try{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            if(mode!=Mode.DEMO){
                final int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                if(min<=0)throw new IOException("This input does not offer 48 kHz audio.");
                final AudioFormat af=new AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build();
                mic=new AudioRecord.Builder().setAudioSource(unprocessed?MediaRecorder.AudioSource.UNPROCESSED:MediaRecorder.AudioSource.VOICE_RECOGNITION).setAudioFormat(af).setBufferSizeInBytes(Math.max(min,BLOCK*8)).build();
                if(mic.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Android could not open the microphone.");
                if(input!=null&&!mic.setPreferredDevice(input))throw new IOException("Android did not accept the selected input.");
                mic.startRecording();
                if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("The input did not start.");
                AudioDeviceInfo active=mic.getRoutedDevice();
                if(active!=null){if(input!=null&&active.getId()!=input.getId())throw new IOException("Android routed recording to a different input. Check your connection.");route=active.getProductName().toString();}
                else if(input!=null)route="Selected input · route not yet reported";
            }
            if(mode!=Mode.LEARN){raw=new AudioCore.Wav(rawPart);clean=new AudioCore.Wav(cleanPart);}
            long start=SystemClock.elapsedRealtime();
            while(!stopping&&written<RATE*120L&&SystemClock.elapsedRealtime()-start<10*60_000L){
                int n;
                if(mode==Mode.DEMO){
                    for(int i=0;i<BLOCK;i++,demoStep++)in[i]=(short)Math.round(2700*(Math.sin(2*Math.PI*440*demoStep/RATE)+Math.sin(2*Math.PI*50*demoStep/RATE)));
                    n=BLOCK;Thread.sleep(20);
                }else{
                    n=mic.read(in,0,BLOCK,AudioRecord.READ_BLOCKING);
                    if(n<0){if(!stopping)issue="Audio input stopped. Any captured audio was saved.";break;} if(n==0)continue;
                }
                if(mode==Mode.LEARN){
                    int add=Math.min(n,learning.length-learnedFrames);System.arraycopy(in,0,learning,learnedFrames,add);learnedFrames+=add;
                    if(learnedFrames>=learning.length){learned=AudioCore.estimate(learning,learnedFrames);break;}
                    continue;
                }
                int peak=0,sourcePeak=0;boolean nowClean=cleanup;int nowGain=gain;
                for(int i=0;i<n;i++){sourcePeak=Math.max(sourcePeak,Math.abs((int)in[i]));orig[i]=AudioCore.scale(in[i],nowGain);peak=Math.max(peak,Math.abs((int)orig[i]));short f=filter.clean(orig[i]);filtered[i]=nowClean?f:orig[i];}
                if(quietSeconds>0&&!manualPause){
                    if(sourcePeak<=130){soundFrames=0;quietFrames+=n;if(quietFrames>=RATE*(long)quietSeconds)autoPaused=true;}
                    else{quietFrames=0;soundFrames+=n;if(soundFrames>=RATE/10L)autoPaused=false;}
                }else{quietFrames=0;soundFrames=0;autoPaused=false;}
                if(!manualPause&&!autoPaused){int add=(int)Math.min(n,RATE*120L-written);raw.write(orig,add);clean.write(filtered,add);written+=add;usedClean|=nowClean;}
                copyIfRequested(rawPart,written);
                long now=SystemClock.elapsedRealtime();
                if(now-lastCheckpoint>=900&&written>0){raw.checkpoint();clean.checkpoint();lastCheckpoint=now;}
                if(now-lastUpdate>=100){if(mic!=null){AudioDeviceInfo active=mic.getRoutedDevice();if(active!=null){if(input!=null&&input.getId()!=active.getId()){issue="The selected input changed. Captured audio was saved.";break;}route=active.getProductName().toString();}}sink.level(written,peak,autoPaused,route);lastUpdate=now;}
            }
            if(written>=RATE*120L)issue="Two-minute preview limit reached. Take saved.";
        }catch(SecurityException x){issue="Microphone access was not available.";}
         catch(IOException x){issue=x.getMessage()==null?"Could not save the take. Check available storage.":x.getMessage();}
         catch(Exception x){issue="Could not complete the recording. Open Recording files to check for a recovery copy.";}
        finally{
            if(mic!=null){try{mic.stop();}catch(IllegalStateException ignored){}mic.release();}
            copyIfRequested(rawPart,written);
            try{outRaw=finish(raw,rawPart);}catch(IOException x){issue="The original was interrupted. Try Recovery in Recording files.";}
            try{
                if(usedClean)outClean=finish(clean,cleanPart);
                else if(clean!=null){clean.close();cleanPart.delete();}
            }catch(IOException x){if(issue==null)issue="The cleaned copy was interrupted. Your original was kept when possible.";}
            sink.done(outRaw,outClean,learned,issue);
        }
    }
}



