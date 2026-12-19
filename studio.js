'use strict';
const el = id => document.getElementById(id);
const start = el('start'), sample = el('sample'), pause = el('pause'), stop = el('stop');
const player = el('player'), save = el('save');
let job = null, url = '', busy = false;
function phase(name, message) { el('phase').textContent=name.toUpperCase(); el('status').textContent=message; }
function controls(){ const state=job?.rec?.state;
 start.disabled=sample.disabled=!!job||busy;
 pause.disabled=stop.disabled=busy||!state||state==='inactive';
 pause.textContent=state==='paused'?'Resume':'Pause'; }
function timer(ms){const s=Math.floor(ms/1000);el('timer').textContent=[Math.floor(s/60),s%60].map(x=>String(x).padStart(2,'0')).join(':');}
function elapsed(j){return j.elapsed+(j.activeSince===null?0:performance.now()-j.activeSince);}
function clean(j){clearInterval(j.tick);j.stream?.getTracks().forEach(t=>t.stop());j.ctx?.close().catch(()=>{});}
function finish(j){
 if(job!==j)return;
 const ms=elapsed(j);clean(j);job=null;busy=false;timer(ms);el('level').value=0; controls();
 if(!j.parts.length){ phase('Ready',j.failure||'No audio was captured. Try a new take.');return; }
 const mime=j.rec.mimeType||j.parts[0].type||'application/octet-stream';
 const ext=mime.includes('webm')?'webm':mime.includes('ogg')?'ogg':mime.includes('mp4')?'m4a':'audio';
 const blob=new Blob(j.parts,{type:mime});if(url)URL.revokeObjectURL(url);url=URL.createObjectURL(blob);
 player.src=url;save.href=url;save.download='ntk-recorder-'+new Date().toISOString().replace(/[:.]/g,'-')+'.'+ext;
 el('result').hidden=false;el('format').textContent=ext.toUpperCase()+' · '+Math.ceil(blob.size/1024)+' KB';
 phase('Ready',j.failure?'Recording ended early. Download the available audio and check playback.':'Take ready. Play it back or download it.');
}
function end(j){ if(job!==j||j.stopping)return; j.stopping=true; j.elapsed=elapsed(j);j.activeSince=null; busy=true;controls();
 if(j.rec.state==='inactive'){finish(j);return;}phase('Saving','Preparing your take…');j.rec.stop(); }
async function begin(demo){
 if(job||busy)return;
 if(!window.MediaRecorder||!window.isSecureContext||(!demo&&!navigator.mediaDevices?.getUserMedia)){phase('Unavailable','Use a compatible browser over HTTPS for recording.');return;}
 if(url&&!window.confirm('Start a new take? Download your previous take first if you want to keep it.'))return;
 const j={parts:[],elapsed:0,activeSince:null,stopping:false};busy=true;controls();
 phase('Starting',demo?'Starting the local test signal…':'Allow microphone access to continue.');
 try{
  const Audio=window.AudioContext||window.webkitAudioContext;
  if(Audio){j.ctx=new Audio();j.ctx.resume().catch(()=>{});}
  if(demo){if(!j.ctx)throw Error('The test signal needs browser audio support.');const dst=j.ctx.createMediaStreamDestination();const osc=j.ctx.createOscillator(), gain=j.ctx.createGain();osc.frequency.value=440;gain.gain.value=.09;osc.connect(gain);gain.connect(dst);osc.start();j.stream=dst.stream;}
  else j.stream=await navigator.mediaDevices.getUserMedia({audio:true,video:false});
  if(j.ctx){try{j.meter=j.ctx.createAnalyser();j.meter.fftSize=256;j.buffer=new Uint8Array(256);j.ctx.createMediaStreamSource(j.stream).connect(j.meter);}catch{}}
  const preferred=['audio/webm;codecs=opus','audio/ogg;codecs=opus','audio/mp4'].find(type=>MediaRecorder.isTypeSupported(type));
  j.rec=new MediaRecorder(j.stream,preferred?{mimeType:preferred}:{});
  j.rec.ondataavailable=e=>{if(e.data.size)j.parts.push(e.data);};
  j.rec.onstop=()=>finish(j);
  j.rec.onerror=()=>{j.failure='The browser could not record audio.';end(j);};
  j.stream.getAudioTracks().forEach(t=>t.addEventListener('ended',()=>{j.failure='Input disconnected.';end(j);},{once:true}));
  job=j;j.rec.start(500);j.activeSince=performance.now();busy=false;
  timer(0);player.pause();el('result').hidden=true;el('format').textContent=demo?'Local test signal':'Microphone';
  phase('Recording',demo?'Recording a test tone. The microphone is not in use.':'Recording locally. Keep this tab open.');
  controls();j.tick=setInterval(()=>{const ms=elapsed(j);timer(ms);if(ms>=120000){end(j);return;}
  if(j.meter&&j.rec.state==='recording'){j.meter.getByteTimeDomainData(j.buffer);el('level').value=Math.min(1,Math.max(...j.buffer.map(x=>Math.abs(x-128)))/55);}else el('level').value=0;},100);
 }catch(e){clean(j);job=null;busy=false;controls();el('result').hidden=!url;phase('Ready',e.name==='NotAllowedError'?'Microphone access was not granted. You can still use the test tone.':e.name==='NotFoundError'?'No microphone was detected. Check your input or use the test tone.':'Could not start recording in this browser.');}
}
start.onclick=()=>begin(false);sample.onclick=()=>begin(true);stop.onclick=()=>{if(job)end(job);};
pause.onclick=()=>{const j=job;if(!j||j.stopping)return;if(j.rec.state==='recording'){j.rec.pause();j.elapsed=elapsed(j);j.activeSince=null;phase('Paused','Paused. Resume or stop to save the take.');}
 else if(j.rec.state==='paused'){j.rec.resume();j.activeSince=performance.now();phase('Recording','Recording locally.');}controls();};
window.addEventListener('beforeunload',e=>{if(job||busy){e.preventDefault();e.returnValue='';}});

