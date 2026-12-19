'use strict';
const RecorderRecovery=(()=>{
 let dbPromise;
 function db(){
  if(!dbPromise)dbPromise=new Promise((resolve,reject)=>{
   const r=indexedDB.open('ntk-recorder-level-desk-local-v1',1);
   r.onupgradeneeded=()=>{r.result.createObjectStore('takes',{keyPath:'id'});r.result.createObjectStore('chunks',{keyPath:['id','index']});};
   r.onsuccess=()=>{r.result.onversionchange=()=>{r.result.close();dbPromise=null;};resolve(r.result);};
   r.onerror=()=>reject(r.error);r.onblocked=()=>reject(Error('Browser recovery storage is blocked.'));
  }).catch(e=>{dbPromise=null;throw e;});
  return dbPromise;
 }
 async function run(stores,mode,action){
  const d=await db();
  return new Promise((resolve,reject)=>{
   const tx=d.transaction(stores,mode);let value;
   tx.oncomplete=()=>resolve(value);
   tx.onabort=()=>reject(tx.error||Error('Recovery storage transaction was cancelled.'));
   try{action(tx,v=>{value=v;});}catch(e){try{tx.abort();}catch{}reject(e);}
  });
 }
 const range=id=>IDBKeyRange.bound([id,0],[id,Number.MAX_SAFE_INTEGER]);
 async function create(id,name,rate){
  return run(['takes'],'readwrite',(tx,done)=>{
   const takes=tx.objectStore('takes'), r=takes.count();
   r.onsuccess=()=>{
    if(r.result>=5){done(false);return;}
    takes.add({id,name,rate,frames:0,started:Date.now(),updated:Date.now(),status:'recording',blocks:0,cleanUsed:false});done(true);
   };
  });
 }
 async function append(id,blocks,cleanUsed,closed=false){
  return run(['takes','chunks'],'readwrite',(tx,done)=>{
   const takes=tx.objectStore('takes'),chunks=tx.objectStore('chunks'),r=takes.get(id);
   r.onsuccess=()=>{
    const rec=r.result;if(!rec){done(false);return;}
    for(const block of blocks){chunks.add({id,index:rec.blocks++,raw:block.raw,clean:block.clean});rec.frames+=block.raw.length;}
    rec.updated=Date.now();rec.cleanUsed||=cleanUsed;if(closed)rec.status='stopped';takes.put(rec);done(true);
   };
  });
 }
 async function list(){return run(['takes'],'readonly',(tx,done)=>{const r=tx.objectStore('takes').getAll();r.onsuccess=()=>done(r.result.sort((a,b)=>b.started-a.started));});}
 async function load(id){
  return run(['takes','chunks'],'readonly',(tx,done)=>{
   const r=tx.objectStore('takes').get(id),b=tx.objectStore('chunks').getAll(range(id));
   b.onsuccess=()=>done(r.result?{meta:r.result,blocks:b.result}:null);
  });
 }
 async function remove(id){
  return run(['takes','chunks'],'readwrite',(tx)=>{tx.objectStore('takes').delete(id);tx.objectStore('chunks').delete(range(id));});
 }
 return {create,append,list,load,remove};
})();
