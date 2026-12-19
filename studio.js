'use strict';
const E=id=>document.getElementById(id);
const val=id=>Number(E(id).value)/100;
const known={theme:'System',meter:'Studio Bar',palette:'Gold',voice:true,hum:true,clean:true,listen:false,reference:50};
let job=null,busy=false,files=[],profileLearned=false;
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
function finish(j){
 if(job!==j)return;stamp(j.elapsed);close(j);job=null;busy=false;
 known.listen=false;pressed('listen','Headphones',false);
 E('level').value=0;E('db').textContent='−∞ dBFS';state();
 if(!j.raw.length){announce('Standby',j.error||'No audio was captured. Try another take.');return;}
 releaseFiles();const name=baseName(),raw=blobLink(E('save'),wav(j.raw,j.ctx.sampleRate),name+'.wav');
 let playable=raw;
 if(j.cleanUsed){playable=blobLink(E('save-clean'),wav(j.cleaned,j.ctx.sampleRate),name+' - Clean.wav');}
 E('save-clean').hidden=!j.cleanUsed;E('player').src=playable;E('result').hidden=false;
 announce('Saved',j.error?j.error+' Download the available WAV.':j.cleanUsed?'Original and cleaned WAV ready. Download before closing.':'Original WAV ready. Download before closing.');
}
function end(j,message=''){
 if(job!==j||j.stopping)return;
 j.error=message;j.stopping=true;j.elapsed=elapsed(j);j.since=null;state();
 announce('Saving','Preparing your WAV files…');j.capture.port.postMessage('flush');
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
  const j={ctx,stream,demo,raw:[],cleaned:[],elapsed:0,since:performance.now(),stopping:false,paused:false,cleanUsed:false};
  let sr;
  if(demo){const mixed=ctx.createGain();mixed.gain.value=.08;for(const hz of [440,50]){const o=ctx.createOscillator();o.frequency.value=hz;o.connect(mixed);o.start();}sr=mixed;}
  else sr=ctx.createMediaStreamSource(stream);
  const make=()=>ctx.createGain();j.recordGain=make();j.wet=make();j.dry=make();j.monitor=make();const clean=make(), silent=make();silent.gain.value=0;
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
  cap.port.onmessage=e=>{if(job!==j)return;if(e.data.done){finish(j);return;}j.raw.push(e.data.raw);j.cleaned.push(e.data.clean);if(j.raw.length===1)state();};
  stream?.getAudioTracks().forEach(t=>t.addEventListener('ended',()=>end(j,'Input disconnected.'),{once:true}));
  job=j;busy=false;gain();state();
  E('player').pause();E('result').hidden=true;
  announce('Recording',demo?'Recording test signal (440 Hz with a 50 Hz hum sample). No mic in use.':'Recording locally. Keep this tab open.');
  j.tick=setInterval(()=>{
    const ms=elapsed(j);stamp(ms);if(ms>=120000){end(j);return;}
    let peak=0;if(!j.paused){analyzer.getFloatTimeDomainData(data);for(const x of data)peak=Math.max(peak,Math.abs(x));}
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
E('pause').onclick=()=>{const j=job;if(!j||j.stopping)return;if(j.paused){j.paused=false;j.since=performance.now();j.capture.port.postMessage('resume');announce('Recording','Recording locally.');}
 else{j.elapsed=elapsed(j);j.since=null;j.paused=true;j.capture.port.postMessage('pause');announce('Paused','Paused. Resume or stop and save.');}gain();state();};
E('settings').onclick=()=>{const open=E('setup').hidden;E('setup').hidden=!open;E('studio-controls').hidden=open;E('settings').setAttribute('aria-expanded',String(open));E('settings').textContent=open?'Back to Record':'Settings';};
E('mini').onclick=()=>{const on=E('desk').classList.toggle('compact');E('mini').textContent=on?'Expand':'Mini mode';E('mini').setAttribute('aria-pressed',String(on));};
E('files').onclick=()=>{if(!files.length||E('result').hidden){E('status').textContent='Stop a take to display the download links here.';return;}E('result').scrollIntoView({block:'nearest'});E('save').focus();};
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

