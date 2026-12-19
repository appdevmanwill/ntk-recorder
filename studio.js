'use strict';
const E=id=>document.getElementById(id);
const val=id=>Number(E(id).value)/100;
const known={theme:'System',meter:'Studio Bar',palette:'Gold',voice:true,hum:true,clean:true,listen:false,reference:50};
let job=null,busy=false,files=[],profileLearned=false,recoveryOpen=false;
const formats=[
 ['audio/mpeg','MP3','mp3'],
 ['audio/mp4;codecs=mp4a.40.2','AAC / M4A','m4a'],
 ['audio/ogg;codecs=opus','Ogg / Opus','ogg'],
 ['audio/webm;codecs=opus','WebM / Opus','webm']
].filter(([mime])=>window.MediaRecorder?.isTypeSupported(mime));
for(const [mime,label] of formats)E('encoder').add(new Option('WAV + '+label,mime));
const clip=(x,min,max)=>Math.min(max,Math.max(min,x));
function announce(phase,message){E('phase').textContent=phase.toUpperCase();E('status').textContent=message;}
function stamp(ms){const s=Math.floor(Math.max(0,ms)/1000);E('timer').textContent=[Math.floor(s/3600),Math.floor(s%3600/60),s%60].map(n=>String(n).padStart(2,'0')).join(':');}
function elapsed(j){return j.elapsed+(j.since===null?0:performance.now()-j.since);}
function pressed(id,name,value){E(id).setAttribute('aria-pressed',String(value));E(id).textContent=name+': '+(value?'On':'Off');}
function state(){
 E('start').disabled=E('sample').disabled=E('learn').disabled=E('devices').disabled=E('input').disabled=!!job||busy;
 E('pause').disabled=E('stop').disabled=!job||busy||job.stopping;
 E('pause').textContent=job?.paused?'Resume':'Pause';
 E('live').disabled=!job||busy||job.stopping||!job.raw.length;
 for(const id of ['backup','encoder','auto'])E(id).disabled=!!job||busy;
 const selected=!!E('saved').value;
 E('recover').disabled=E('forget').disabled=!!job||busy||!selected;
 E('saved').disabled=!!job||busy;
}
function theme(){const dark=known.theme==='Dark'||known.theme==='System'&&matchMedia('(prefers-color-scheme: dark)').matches;document.documentElement.dataset.theme=dark?'dark':'light';E('theme').textContent='Theme: '+known.theme;}
function gain(){
 E('record-number').textContent=E('rec-gain').value+'%';E('monitor-number').textContent=E('volume').value+'%';
 if(!job)return;
 job.recordGain.gain.value=val('rec-gain');
 job.monitor.gain.value=known.listen&&!job.paused&&!job.demo?val('volume'):0;
 job.voiceFilter.gain.value=known.voice?2.5:0;
 const wet=known.clean&&known.hum;job.cleanUsed||=wet;
 job.wet.gain.value=wet?1:0;job.dry.gain.value=wet?0:1;
}
function close(j){clearInterval(j.tick);j.stream?.getTracks().forEach(t=>t.stop());j.ctx.close().catch(()=>{});}
function audioContext(){const Audio=window.AudioContext||window.webkitAudioContext;if(!Audio||!isSecureContext)throw Error('Use a compatible browser over HTTPS.');return new Audio({latencyHint:'interactive'});}
function idealInput(){const deviceId=E('input').value;return {audio:{...(deviceId?{deviceId:{exact:deviceId}}:{}),channelCount:{ideal:1},echoCancellation:false,noiseSuppression:false,autoGainControl:false},video:false};}
async function inputs(){
 const list=await navigator.mediaDevices.enumerateDevices();const last=E('input').value;
 E('input').replaceChildren(new Option('Browser default input',''));
 list.filter(x=>x.kind==='audioinput'&&x.deviceId&&x.deviceId!=='default').forEach((d,i)=>E('input').add(new Option(d.label||'Audio input '+(i+1),d.deviceId)));
 if([...E('input').options].some(o=>o.value===last))E('input').value=last;
}
function wav(parts,rate){
 const size=parts.reduce((n,p)=>n+p.length,0),bytes=new ArrayBuffer(44+size*2),view=new DataView(bytes);
 const s=(pos,label)=>{for(let i=0;i<label.length;i++)view.setUint8(pos+i,label.charCodeAt(i));};
 s(0,'RIFF');view.setUint32(4,bytes.byteLength-8,true);s(8,'WAVE');s(12,'fmt ');view.setUint32(16,16,true);view.setUint16(20,1,true);view.setUint16(22,1,true);view.setUint32(24,rate,true);view.setUint32(28,rate*2,true);view.setUint16(32,2,true);view.setUint16(34,16,true);s(36,'data');view.setUint32(40,size*2,true);
 let p=44;for(const a of parts)for(const x of a){const y=clip(x,-1,1);view.setInt16(p,Math.round(y<0?y*32768:y*32767),true);p+=2;}
 return new Blob([bytes],{type:'audio/wav'});
}
function baseName(){return (E('name').value.trim().replace(/[^\p{L}\p{N} ._-]/gu,'_').replace(/^[. ]+|[. ]+$/g,'')||'Voice take')+' - '+new Date().toISOString().slice(0,19).replace(/[:T]/g,'-');}
function releaseFiles(){for(const f of files)URL.revokeObjectURL(f);files=[];}
function blobLink(node,blob,name){const u=URL.createObjectURL(blob);files.push(u);node.href=u;node.download=name;return u;}
async function refreshRecovery({discover=false,autoOpen=false}={}){
 if(!recoveryOpen&&!discover)return;
 const s=E('saved'),prior=s.value;
 try{
  const takes=await RecorderRecovery.list();
  const interrupted=takes.find(t=>t.frames>0&&t.status!=='stopped');
  E('recovery-found').hidden=!takes.length;
  E('recovery-found-label').textContent=interrupted?'An interrupted take is available.':'Local recovery copies are available.';
  if(autoOpen&&interrupted&&!job&&!busy){
   recoveryOpen=true;E('recovery').hidden=false;E('files').setAttribute('aria-expanded','true');
  }
  if(!recoveryOpen)return;
  s.replaceChildren(new Option(takes.length?'Select a recording':'No saved takes',''));
  for(const rec of takes){
   const sec=(rec.frames/rec.rate).toFixed(1);
   const mark=rec.status==='stopped'?'Stopped':'In progress or interrupted';
   s.add(new Option(rec.name+' · '+sec+' s · '+mark,rec.id));
  }
  if([...s.options].some(o=>o.value===prior)&&prior)s.value=prior;
  else if(autoOpen&&interrupted)s.value=interrupted.id;
 }catch{E('backup-state').textContent='Browser recovery storage is unavailable.';}
 state();
}
function backupFailed(j){
 j.backupFailed=true;
 const message='Recovery storage is full or unavailable. Stop and download your WAV before closing.';
 E('backup-state').textContent=message;
 if(job===j&&!j.stopping)E('status').textContent=message;
}
function queueBackup(j,closed=false){
 if(!j.backupId||j.backupFailed)return;
 const blocks=j.pending.splice(0),cleanUsed=j.cleanUsed;
 j.backupQueue=j.backupQueue.then(async()=>{
  if(j.backupFailed)return;
  if(!await RecorderRecovery.append(j.backupId,blocks,cleanUsed,closed))backupFailed(j);
 }).catch(()=>backupFailed(j));
 if(closed)j.backupQueue.then(()=>refreshRecovery({discover:true}));
}
function showWavs(name,rate,raw,clean,cleanUsed,extra,choice){
 releaseFiles();const source=blobLink(E('save'),wav(raw,rate),name+'.wav');
 const playable=cleanUsed?blobLink(E('save-clean'),wav(clean,rate),name+' - Clean.wav'):source;
 E('save-clean').hidden=!cleanUsed;E('player').src=playable;E('result').hidden=false;
 E('save-extra').hidden=!(extra&&choice);
 if(extra&&choice){E('save-extra').textContent='Download '+choice[1];blobLink(E('save-extra'),extra,name+'.'+choice[2]);}
}
function finish(j){
 if(job!==j)return;queueBackup(j,true);stamp(j.elapsed);close(j);job=null;busy=false;
 known.listen=false;pressed('listen','Headphones',false);
 E('level').value=0;E('db').textContent='−∞ dBFS';state();
 if(!j.raw.length){announce('Standby',j.error||'No audio was captured. Try another take.');return;}
 const extra=j.encoded?.length?new Blob(j.encoded,{type:j.enc?.mimeType||j.choice?.[0]}):null;
 showWavs(j.name,j.ctx.sampleRate,j.raw,j.cleaned,j.cleanUsed,extra,j.choice);
 const ready=j.cleanUsed?'Original and cleaned WAV ready.':'Original WAV ready.';
 announce('Saved',j.error?j.error+' Download the available WAV.':ready+(j.choice&&!extra?' The extra format was unavailable; WAV was kept.':' Download before closing.')+(j.backupFailed?' No recovery copy was saved.':''));
}
function afterStop(j){if(j.flushed&&(!j.enc||j.encFinished))finish(j);}
function end(j,message=''){
 if(job!==j||j.stopping)return;
 j.error=message;j.stopping=true;j.elapsed=elapsed(j);j.since=null;state();
 announce('Saving','Preparing your audio files…');j.capture.port.postMessage('flush');
 if(j.enc&&j.enc.state!=='inactive'){try{j.enc.stop();}catch{j.encFinished=true;}}
 setTimeout(()=>{if(job===j)finish(j);},1600);
}
async function begin(demo){
 if(job||busy)return;
 if(files.length&&!confirm('Replace the previous take? Download it first if you want to keep it.'))return;
 let ctx,stream;
 busy=true;state();announce('Starting',demo?'Preparing the test tone…':'Allow the browser to use your selected microphone.');
 try{
  ctx=audioContext(); const resume=ctx.resume();
  if(!demo){stream=await navigator.mediaDevices.getUserMedia(idealInput());}
  await resume;await ctx.audioWorklet.addModule('./capture-worklet.js');
  const j={ctx,stream,demo,raw:[],cleaned:[],elapsed:0,since:null,stopping:false,paused:false,cleanUsed:false,name:baseName(),pending:[],backupQueue:Promise.resolve(),auto:Number(E('auto').value)};
  if(E('backup').checked){
   try{const id=crypto.randomUUID();if(await RecorderRecovery.create(id,j.name,ctx.sampleRate))j.backupId=id;else backupFailed(j);}
   catch{backupFailed(j);}
  }
  j.choice=formats.find(x=>x[0]===E('encoder').value);
  let sr;
  if(demo){const mixed=ctx.createGain();mixed.gain.value=.08;for(const hz of [440,50]){const o=ctx.createOscillator();o.frequency.value=hz;o.connect(mixed);o.start();}sr=mixed;}
  else sr=ctx.createMediaStreamSource(stream);
  const make=()=>ctx.createGain();j.recordGain=make();j.wet=make();j.dry=make();j.monitor=make();const clean=make(), silent=make();silent.gain.value=0;j.monitor.gain.value=0;j.dry.gain.value=1;j.wet.gain.value=0;
  const cap=new AudioWorkletNode(ctx,'take-capture',{numberOfInputs:2,numberOfOutputs:1,outputChannelCount:[1],channelCount:1,channelCountMode:'explicit'});j.capture=cap;
  const analyzer=ctx.createAnalyser();analyzer.fftSize=512;const data=new Float32Array(analyzer.fftSize);
  sr.connect(j.recordGain);j.recordGain.connect(analyzer);j.recordGain.connect(cap,0,0);
  j.recordGain.connect(j.dry).connect(clean);
  let chain=j.recordGain;
  for(let h=1;h<=4;h++){const f=ctx.createBiquadFilter();f.type='notch';f.frequency.value=known.reference*h;f.Q.value=22;chain.connect(f);chain=f;}
  chain.connect(j.wet).connect(clean);clean.connect(cap,0,1);
  j.voiceFilter=ctx.createBiquadFilter();j.voiceFilter.type='peaking';j.voiceFilter.frequency.value=2400;j.voiceFilter.Q.value=.85;
  clean.connect(j.voiceFilter).connect(j.monitor).connect(ctx.destination);
  cap.connect(silent).connect(ctx.destination);
  if(j.choice){
   try{
    const target=ctx.createMediaStreamDestination();clean.connect(target);
    j.encoded=[];j.enc=new MediaRecorder(target.stream,{mimeType:j.choice[0]});
    j.enc.ondataavailable=e=>{if(e.data.size)j.encoded.push(e.data);};
    j.enc.onerror=()=>{j.encFinished=true;afterStop(j);};
    j.enc.onstop=()=>{j.encFinished=true;afterStop(j);};
    j.enc.start(400);
   }catch{j.enc=null;}
  }
  cap.port.onmessage=e=>{if(job!==j)return;if(e.data.done){j.flushed=true;afterStop(j);return;}j.raw.push(e.data.raw);j.cleaned.push(e.data.clean);if(j.raw.length===1)state();
   if(j.backupId&&!j.backupFailed){j.pending.push(e.data);if(j.pending.length>=10)queueBackup(j);}
  };
  stream?.getAudioTracks().forEach(t=>t.addEventListener('ended',()=>end(j,'Input disconnected.'),{once:true}));
  job=j;j.since=performance.now();busy=false;gain();state();
  E('player').pause();E('result').hidden=true;
  announce('Recording',demo?'Recording test signal (440 Hz with a 50 Hz hum sample). No mic in use.':'Recording locally. Keep this tab open.'+(j.backupFailed?' Recovery unavailable; download when done.':''));
  j.tick=setInterval(()=>{
    const ms=elapsed(j);stamp(ms);if(ms>=120000){end(j);return;}
    let peak=0;if(!j.paused||j.paused==='silence'){analyzer.getFloatTimeDomainData(data);for(const x of data)peak=Math.max(peak,Math.abs(x));}
    if(j.auto&&!j.stopping&&(!j.paused||j.paused==='silence')){
     const quiet=peak<0.004, now=performance.now();
     if(j.paused==='silence'){j.soundCount=quiet?0:(j.soundCount||0)+1;if(j.soundCount>=2)setPaused(j,false);}
     else if(!quiet)j.quietSince=null;
     else{j.quietSince??=now;if(now-j.quietSince>=j.auto*1000)setPaused(j,'silence');}
    }
    const db=peak>0?20*Math.log10(peak):-Infinity;
    E('level').value=clip((db+60)/60,0,1);E('db').textContent=peak>=.99?'CLIPPING':db<=-60?'−∞ dBFS':Math.round(db)+' dBFS';
  },100);
 }catch(e){stream?.getTracks().forEach(t=>t.stop());ctx?.close().catch(()=>{});job=null;busy=false;state();E('result').hidden=!files.length;
 announce('Standby',e.name==='NotAllowedError'?'Microphone access was not granted. Try the test tone in Settings.':e.name==='NotFoundError'?'No input device found. Check Settings.':'Could not start. Use a compatible HTTPS browser with audio capture support.');}
}
function estimateHum(pieces,rate){
 const total=pieces.reduce((n,a)=>n+a.length,0);if(total<rate*.45)return null;
 const samples=new Float64Array(Math.floor(total/8));let idx=0,off=0;for(const block of pieces)for(const v of block){if(off%8===0&&idx<samples.length)samples[idx++]=v;off++;}
 const r=rate/8;
 const power=f=>{const c=2*Math.cos(2*Math.PI*f/r);let a=0,b=0;for(let i=0;i<idx;i++){const q=samples[i]*(.5-.5*Math.cos(2*Math.PI*i/(idx-1)))+c*a-b;b=a;a=q;}return a*a+b*b-c*a*b;};
 const noise=(power(43)+power(57)+power(66))/3;let best=50,score=0;
 for(let f=47;f<=53;f+=.25){const x=power(f);if(x>score){best=f;score=x;}}
 return score>Math.max(idx*idx*0.000001,noise*9)?best:null;
}
async function learn(){
 if(job||busy)return;let ctx,stream;
 busy=true;state();announce('Learning','Allow the selected microphone. Keep speech and music quiet for two seconds.');
 try{
  ctx=audioContext();const ready=ctx.resume();stream=await navigator.mediaDevices.getUserMedia(idealInput());await ready;
  await ctx.audioWorklet.addModule('./capture-worklet.js');
  const cap=new AudioWorkletNode(ctx,'take-capture',{numberOfInputs:2,channelCount:1,channelCountMode:'explicit'});
  const sink=ctx.createGain();sink.gain.value=0;ctx.createMediaStreamSource(stream).connect(cap);cap.connect(sink).connect(ctx.destination);
  const samples=[];const done=new Promise((resolve,reject)=>{const deadline=setTimeout(()=>reject(Error('Calibration timed out')),4100);cap.port.onmessage=e=>{if(e.data.done){clearTimeout(deadline);resolve();}else samples.push(e.data.raw);};});setTimeout(()=>cap.port.postMessage('flush'),2000);await done;
  const hz=estimateHum(samples,ctx.sampleRate);
  if(hz!==null){known.reference=hz;profileLearned=true;known.clean=true;known.hum=true;pressed('cleanup','Live cleanup',true);pressed('hum','Hum filter',true);}
  announce('Standby',hz===null?(profileLearned?'No new hum found. Previous profile is still active.':'No clear generator hum found. Default 50 Hz filter is still available.'):'Hum profile ready: '+hz.toFixed(2)+' Hz. No calibration audio was saved.');
 }catch{announce('Standby','Could not learn hum. Check microphone permissions and the selected device.');}
 finally{stream?.getTracks().forEach(t=>t.stop());ctx?.close().catch(()=>{});busy=false;state();}
}
E('start').onclick=()=>begin(false);E('sample').onclick=()=>begin(true);E('stop').onclick=()=>{if(job)end(job);};
function setPaused(j,reason){
 if(job!==j||j.stopping)return;
 if(!reason){j.paused=false;j.since=performance.now();j.quietSince=null;j.soundCount=0;j.capture.port.postMessage('resume');if(j.enc?.state==='paused')j.enc.resume();announce('Recording','Recording locally.');}
 else{j.elapsed=elapsed(j);j.since=null;j.paused=reason;j.capture.port.postMessage('pause');if(j.enc?.state==='recording')j.enc.pause();queueBackup(j);announce('Paused',reason==='silence'?'Paused for silence. Recording resumes when sound returns.':'Paused. Resume or stop and save.');}
 gain();state();
}
E('pause').onclick=()=>{if(job&&!job.stopping)setPaused(job,job.paused?false:'manual');};
E('settings').onclick=()=>{const open=E('setup').hidden;E('setup').hidden=!open;E('studio-controls').hidden=open;E('settings').setAttribute('aria-expanded',String(open));E('settings').textContent=open?'Back to Record':'Settings';};
E('mini').onclick=()=>{const on=E('desk').classList.toggle('compact');E('mini').textContent=on?'Expand':'Mini mode';E('mini').setAttribute('aria-pressed',String(on));};
function openRecordingFiles(open){
 recoveryOpen=open;E('recovery').hidden=!open;E('files').setAttribute('aria-expanded',String(open));
 if(open){refreshRecovery();E('recovery').scrollIntoView({block:'nearest'});}
}
E('files').onclick=()=>openRecordingFiles(!recoveryOpen);
E('open-recovery').onclick=()=>{openRecordingFiles(true);E('saved').focus();};
refreshRecovery({discover:true,autoOpen:true});
document.addEventListener('visibilitychange',()=>{if(document.hidden&&job)queueBackup(job);});
E('saved').onchange=state;
E('recover').onclick=async()=>{
 if(job||busy||!E('saved').value)return;
 if(files.length&&!confirm('Replace the current playback view with this recovered take? Download the current take first if you want to keep it.'))return;
 const id=E('saved').value;busy=true;state();
 try{const r=await RecorderRecovery.load(id);if(!r?.blocks.length)throw Error();showWavs(r.meta.name+' - Recovered',r.meta.rate,r.blocks.map(x=>x.raw),r.blocks.map(x=>x.clean),r.meta.cleanUsed);E('backup-state').textContent='Recovered WAV is ready above. This does not remove the stored copy.';E('result').scrollIntoView({block:'nearest'});}
 catch{E('backup-state').textContent='No saved audio could be recovered for this take.';}
 finally{busy=false;state();}
};
E('forget').onclick=async()=>{
 if(job||busy||!E('saved').value||!confirm('Remove this recovery copy from this browser? WAV files you already downloaded will not change.'))return;
 const id=E('saved').value;busy=true;state();try{await RecorderRecovery.remove(id);E('backup-state').textContent='Recovery copy removed.';await refreshRecovery();}
 catch{E('backup-state').textContent='Could not remove the recovery copy.';}finally{busy=false;state();}
};
E('theme').onclick=()=>{const themes=['System','Light','Dark'];known.theme=themes[(themes.indexOf(known.theme)+1)%themes.length];theme();};
matchMedia('(prefers-color-scheme: dark)').addEventListener('change',theme);theme();
E('meter-style').onclick=()=>{const modes=['Studio Bar','Peak','Compact'];known.meter=modes[(modes.indexOf(known.meter)+1)%modes.length];document.querySelector('.graph').dataset.mode=known.meter.toLowerCase();E('meter-style').textContent='Meter: '+known.meter;};
E('palette').onclick=()=>{const choices=['Gold','Mint','Blue'];known.palette=choices[(choices.indexOf(known.palette)+1)%choices.length];document.documentElement.dataset.palette=known.palette.toLowerCase();E('palette').textContent='Palette: '+known.palette;};
for(const [id,key,name] of [['cleanup','clean','Live cleanup'],['hum','hum','Hum filter'],['voice','voice','Voice First'],['listen','listen','Headphones']]){
 E(id).onclick=()=>{if(key==='listen'&&!known.listen&&!confirm('Are headphones connected? Monitoring through speakers can cause feedback.'))return;known[key]=!known[key];pressed(id,name,known[key]);gain();};
}
E('learn').onclick=learn;E('rec-gain').oninput=E('volume').oninput=gain;
E('devices').onclick=async()=>{if(job||busy)return;let stream;busy=true;state();try{stream=await navigator.mediaDevices.getUserMedia(idealInput());await inputs();announce('Standby','Choose an available input. Line In appears only if the browser exposes it.');}catch{announce('Standby','Could not list inputs. Check microphone permission and the connection.');}finally{stream?.getTracks().forEach(t=>t.stop());busy=false;state();}};
E('live').onclick=()=>{const j=job;if(!j||!j.raw.length||j.stopping)return;const a=document.createElement('a'),u=URL.createObjectURL(wav(j.cleanUsed?j.cleaned:j.raw,j.ctx.sampleRate));a.href=u;a.download=baseName()+' - Live.wav';a.click();setTimeout(()=>URL.revokeObjectURL(u),2000);};
window.addEventListener('beforeunload',e=>{if(job||busy){e.preventDefault();e.returnValue='';}});
