class TakeCapture extends AudioWorkletProcessor {
 constructor(){super();this.n=0;this.active=true;this.hasClean=false;this.a=new Float32Array(4096);this.b=new Float32Array(4096);this.port.onmessage=e=>{const m=e.data;if(m==='pause')this.active=false;if(m==='resume')this.active=true;if(m==='flush'){this.active=false;this.flush();this.port.postMessage({done:true});}};}
 flush(){if(!this.n)return;const raw=this.a.slice(0,this.n),clean=this.b.slice(0,this.n);this.port.postMessage({raw,clean},[raw.buffer,clean.buffer]);this.n=0;}
 process(inputs){if(!this.active)return true;const raw=inputs[0]?.[0], clean=inputs[1]?.[0];if(!raw)return true;for(let i=0;i<raw.length;i++){this.a[this.n]=raw[i];this.b[this.n]=clean?.[i]??raw[i];if(++this.n>=this.a.length)this.flush();}return true;}
}
registerProcessor('take-capture',TakeCapture);
