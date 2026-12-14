(function(key,origin){
 if(window!==window.top||location.origin!==origin||window.__localInstalled===key)return;
 const api=window.LocalDevice;
 if(!api)return;
 window.__localInstalled=key;
 const nativeFetch=window.fetch.bind(window);
 let emptyCallNoticeAt=0;
 window.fetch=function(input,init){
  let requestUrl='',method='GET';
  try{
   requestUrl=new URL(typeof input==='string'?input:input.url,location.href).pathname;
   method=String(init?.method||(input instanceof Request?input.method:'GET')).toUpperCase();
  }catch{}
  const response=nativeFetch(input,init);
  if(method==='POST'&&/\/api\/conversation-calls\/[^/]+\/messages$/.test(requestUrl)){
   response.then(result=>{
    if(!result.ok)return;
    result.clone().json().then(data=>{
     if(!Array.isArray(data?.turns)||data.turns.length!==0||!Array.isArray(data?.assistantMessages)||data.assistantMessages.length!==0)return;
     const now=Date.now();
     if(now-emptyCallNoticeAt<10000)return;
     emptyCallNoticeAt=now;
     api.callModelIssue(key);
    }).catch(()=>{});
   }).catch(()=>{});
  }
  return response;
 };
 function followTheme(){
  const pixel=document.createElement('canvas');
  pixel.width=pixel.height=1;
  const paint=pixel.getContext('2d',{willReadFrequently:true});
  if(!paint)return;
  let previous=-1,queued=false;
  function sync(){
   queued=false;
   if(window.__localInstalled!==key)return;
   const root=document.documentElement;
   const style=getComputedStyle(root);
   const background=style.getPropertyValue('--background').trim();
   paint.fillStyle='#16151b';
   paint.fillRect(0,0,1,1);
   for(const color of [style.backgroundColor,document.body&&getComputedStyle(document.body).backgroundColor,background]){
    if(!color||!CSS.supports('color',color))continue;
    paint.fillStyle=color;
    paint.fillRect(0,0,1,1);
   }
   const [r,g,b]=paint.getImageData(0,0,1,1).data;
   const rgb=(r<<16)|(g<<8)|b;
   if(rgb!==previous){api.navigationColor(key,rgb);previous=rgb}
  }
  function schedule(){
   if(!queued){queued=true;requestAnimationFrame(sync)}
  }
  const observer=new MutationObserver(schedule);
  for(const element of [document.documentElement,document.body].filter(Boolean))
   observer.observe(element,{attributes:true});
  if(document.head)observer.observe(document.head,{subtree:true,childList:true,characterData:true});
  matchMedia('(prefers-color-scheme: dark)').addListener(schedule);
  document.addEventListener('visibilitychange',schedule);
  window.addEventListener('pageshow',schedule);
  sync();
 }
 followTheme();
 let recognition=null,screen=null,pending=null,video,ctx;
 const uiKey='marinara-engine-ui';
 function mirrorAlerts(raw){
  try{
   const state=JSON.parse(raw)?.state;
   if(state)api.replyPreferences(key,!!state.conversationMobileNotifications,!!state.generationMobileNotifications);
  }catch{}
 }
 const saveSetting=Storage.prototype.setItem;
 Storage.prototype.setItem=function(name,value){
  const result=saveSetting.apply(this,arguments);
  if(name===uiKey&&this===localStorage)mirrorAlerts(value);
  return result;
 };
 mirrorAlerts(localStorage.getItem(uiKey));
 window.__pastinaChat=()=>{
  const id=localStorage.getItem('marinara-active-chat-id');
  const chat=window.__MARINARA_HOST__?.queryClient?.getQueryData(['chats','detail',id]);
  return [id,chat?.name||id];
 };
 window.__pastinaRefresh=()=>{
  const cache=window.__MARINARA_HOST__?.queryClient;
  if(!cache)return;
  for(const type of ['messages','detail','list'])
   cache.invalidateQueries({queryKey:['chats',type]},{cancelRefetch:false});
 };
 window.__pastinaDisable=async chat=>{
  let success=false;
  try{
   const response=await fetch(origin+'/api/chats/'+encodeURIComponent(chat)+'/metadata',{
    method:'PATCH',
    headers:{'Content-Type':'application/json','x-marinara-csrf':'1'},
    body:JSON.stringify({autonomousMessages:false}),
    redirect:'error'
   });
   if(!response.ok)throw new Error('Chat settings returned HTTP '+response.status);
   const updated=await response.json();
   const meta=typeof updated.metadata==='string'?JSON.parse(updated.metadata):updated.metadata;
   success=meta?.autonomousMessages===false;
  }catch(error){
   console.warn('[Pastina] Could not disable autonomous messages:',error);
  }
  api.autonomousResult(key,chat,success);
  if(success)window.__pastinaRefresh();
 };
 async function engineExport(prefix,match){
  const urls=[...document.querySelectorAll('link[rel="modulepreload"]')].map(link=>link.href);
  urls.push(...performance.getEntriesByType('resource').map(entry=>entry.name));
  for(const url of new Set(urls)){
   if(!url.startsWith(origin+'/assets/'+prefix+'-')||!url.endsWith('.js'))continue;
   const module=await import(url);
   const client=Object.values(module).find(match);
   if(client)return client;
  }
  throw Error('Client unavailable');
 }
 async function* notificationEvents(request){
  const response=await fetch(origin+'/api/generate',{
   method:'POST',redirect:'error',signal:AbortSignal.timeout(175000),
   headers:{'Content-Type':'application/json','x-marinara-csrf':'1'},
   body:JSON.stringify(request)
  });
  if(!response.ok){
   const body=await response.json().catch(()=>null);
   throw Object.assign(new Error('Generation rejected'),{status:response.status,detail:body?.error});
  }
  const reader=response.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer='';
  try{
   for(;;){
    const {value,done}=await reader.read();
    buffer+=value||'';
    const lines=buffer.split('\n');
    buffer=done?'':lines.pop();
    for(const line of lines){
     if(!line.startsWith('data:'))continue;
     const data=line.slice(5).trim();
     if(!data||data==='[DONE]')continue;
     yield JSON.parse(data);
    }
    if(done)return;
   }
  }finally{reader.releaseLock()}
 }
 function replyError(detail,status){
  const message=String(detail?.message||detail||'');
  if(/no connection|connection.*(missing|not found|not configured)|select a connection/i.test(message))
   return 'Check the model connection in this chat.';
  if(status===409)return 'Chat is busy. Check chat before retrying.';
  if(status)return 'Reply request failed (HTTP '+status+'). Check chat.';
  return 'Generation failed. Check chat before retrying.';
 }
 window.__pastinaGenerate=async(id,chatId,text)=>{
  const reply=!!text;
  let error='Generation failed. Check chat.';
  try{
   const client=reply?null:await engineExport('app-dialogs',item=>typeof item?.streamEvents==='function'&&typeof item?.get==='function');
   const nativeAlert=reply?null:await engineExport('notification-sound',item=>typeof item==='function'&&item.toString().includes('.showNotification(')&&!item.toString().includes('serviceWorker'));
   error='Could not load chat. Open Marinara.';
   const response=await fetch(origin+'/api/chats/'+encodeURIComponent(chatId),{cache:'no-store',redirect:'error'});
   if(!response.ok){error='Could not open chat (HTTP '+response.status+').';return}
   const chat=await response.json();
   const meta=typeof chat.metadata==='string'?JSON.parse(chat.metadata):chat.metadata;
   if(meta?.multiplayer||meta?.internalAssistant||(!reply&&chat.mode!=='conversation')){
    error='Choose a private conversation';
    return;
   }
   const ids=typeof chat.characterIds==='string'?JSON.parse(chat.characterIds):chat.characterIds;
   const characterId=ids?.[0];
   if(!reply&&!characterId){error='No character selected';return}
   const ui=JSON.parse(localStorage.getItem(uiKey)||'{}').state||{};
   const request={chatId,connectionId:null,streaming:ui.enableStreaming??true};
   if(reply){request.userMessage=text;request.submissionId=id;}
   else Object.assign(request,{forCharacterId:characterId,autonomous:true,skipPresenceDelay:true});
   let saved=false;
   error='Reply unconfirmed. Check chat before retrying.';
   const events=reply?notificationEvents(request):client.streamEvents('/generate',request,AbortSignal.timeout(175000));
   for await(const event of events){
    if(event.type==='error'){error=replyError(event.data?.error||event.data);return}
    if(event.type==='generation_discarded'){error='Generation discarded. Check chat.';return}
    if(event.type==='message_saved'&&event.data?.role==='user')error='Message saved. Check chat for the response.';
    if(event.type==='message_saved'&&event.data?.role==='assistant')saved=true;
    if(event.type==='done'&&event.data?.messageId)saved=true;
   }
   if(!saved)return;
   error='';
   if(!reply){
    await client.post('/chats/'+chatId+'/autonomous-unread',{characterId}).catch(()=>{});
    if(ui.conversationMobileNotifications||ui.conversationBrowserNotifications){
     const row=await client.get('/characters/'+characterId).catch(()=>null);
     const data=typeof row?.data==='string'?JSON.parse(row.data):row?.data;
     const options={enabled:!!ui.conversationMobileNotifications,characterName:data?.name||'Character',tag:'marinara-chat-'+chatId};
     if(!nativeAlert(options))error='Saved. Check Mobile App settings and focus.';
    }else error='Saved. Enable autonomous Mobile App alerts.';
   }
  }catch(e){if(e.status)error=replyError(e.detail,e.status)}finally{
   api.generationResult(key,id,reply,chatId,error);
   const cache=window.__MARINARA_HOST__?.queryClient;
   cache?.invalidateQueries({queryKey:['chats','messages',chatId]});
   cache?.invalidateQueries({queryKey:['chats','list']});
  }
 };
 const permission=()=>api.permission(key);
 const request=()=>api.request(key);
 function notify(title,body,tag){api.post(key,String(title),String(tag||'message'))}
 const callControls=()=>{
  const stage=document.querySelector('[data-marinara-call-stage]');
  const microphone=stage?.querySelector('button[aria-pressed][title*="microphone"],button[title="Speak with browser speech recognition"],button[title="Stop dictation"]');
  return {end:stage?.querySelector('button[title="End call"]'),microphone,stage};
 };
 let usedMic=false;
 const trackedAudio=new WeakSet(),playingAudio=new Set();
 document.addEventListener('click',event=>{
  if(recentCall>0&&callControls().microphone?.contains(event.target))usedMic=true;
 },true);
 const originalPlay=HTMLAudioElement.prototype.play;
 HTMLAudioElement.prototype.play=function(...args){
  if(recentCall>0&&!trackedAudio.has(this)){
   trackedAudio.add(this);
   const refresh=()=>{
    if(recentCall>0&&!this.paused&&!this.ended&&!this.muted&&this.src.startsWith('blob:'))playingAudio.add(this);
    else playingAudio.delete(this);
    syncCall();
   };
   for(const event of ['playing','pause','ended','emptied','error','volumechange'])this.addEventListener(event,refresh);
  }
  if(continuing&&this.src.startsWith('blob:')){
   traceCall('Playback requested');
   this.addEventListener('playing',()=>traceCall('Playback started'),{once:true});
  }
  return originalPlay.apply(this,args);
 };
 let recentCall=-1,recentName='',recentImage=null,recentPhase='';
 function syncCall(force=false){
  const {end,microphone,stage}=callControls();
  const state=!end?0:!microphone||microphone.disabled||microphone.title==='Stop dictation'?3:microphone.getAttribute('aria-pressed')==='true'?1:2;
  const tile=stage?.querySelector(':scope > div.grid > div:nth-child(2)');
  const name=(tile?.lastElementChild?.textContent||'').trim().slice(0,120);
  const img=tile?.querySelector('img');
  let avatar='';
  if(img?.naturalWidth&&img!==recentImage){
   recentImage=img;
   try{
    const canvas=document.createElement('canvas');
    canvas.width=canvas.height=64;
    const ctx=canvas.getContext('2d');
    const side=Math.min(img.naturalWidth,img.naturalHeight);
    
    ctx.drawImage(img,(img.naturalWidth-side)/2,(img.naturalHeight-side)/2,side,side,0,0,64,64);
    avatar=canvas.toDataURL('image/png').split(',')[1];
   }catch{}
  }
  if(!state){
   recentImage=null;usedMic=false;playingAudio.clear();
   window.__pastinaContinueCall?.(false);
  }
  const label=stage?.firstElementChild?.lastElementChild?.querySelector('span')?.textContent;
  if(state===1)usedMic=true;
  const phase=playingAudio.size?'Responding':['Speaking','Listening','Responding','Live'].includes(label)?label:'';
  if(force||phase!==recentPhase||state!==recentCall||name!==recentName||avatar){
   recentCall=state;recentName=name;recentPhase=phase;api.callState(key,state,name,avatar,phase);
  }
 }
 const vadCallbacks=new Map();
 const setIntervalOriginal=window.setInterval,clearIntervalOriginal=window.clearInterval;
 let lastVadPulse=0,lastSample=0,lastReport=0,peakGap=0,samples=0,nativeTicks=0,quiet=0,rms=0,recorder='idle';
 let observing=false;
 const analyser=window.AnalyserNode?.prototype;
 if(analyser){
  const read=analyser.getByteTimeDomainData;
  analyser.getByteTimeDomainData=function(data){
   const result=read.call(this,data);
   if(observing){
    const now=performance.now(),gap=lastSample?now-lastSample:120;
    let power=0;
    for(const value of data)power+=((value-128)/128)**2;
    rms=Math.sqrt(power/data.length);
    quiet=rms>=.013?0:quiet+Math.min(240,gap);
    samples++;peakGap=Math.max(peakGap,gap);lastSample=now;
   }
   return result;
  };
 }
 if(window.MediaRecorder){
  const start=MediaRecorder.prototype.start;
  MediaRecorder.prototype.start=function(...args){
   const result=start.apply(this,args);
   if(callControls().end){
    recorder='recording';quiet=0;
    let bytes=0;this.addEventListener('dataavailable',e=>{bytes+=e.data.size});
    this.addEventListener('stop',()=>{recorder='stopped';traceCall('Recorder stopped · '+bytes+' bytes')},{once:true});
   }
   return result;
  };
 }
 window.setInterval=function(callback,delay,...args){
  if(delay!==120||typeof callback!=='function'||!Function.prototype.toString.call(callback).includes('getByteTimeDomainData'))
   return setIntervalOriginal.call(this,callback,delay,...args);
  let last=0;
  const wrapped=(native=false)=>{
   const now=performance.now();
   if(continuing&&now-last<90)return;
   last=lastVadPulse=now;
   if(native)nativeTicks++;
   observing=true;
   try{callback(...args)}finally{observing=false}
  };
  const id=setIntervalOriginal.call(this,()=>wrapped(),delay);
  vadCallbacks.set(id,wrapped);
  return id;
 };
 window.clearInterval=function(id){vadCallbacks.delete(id);return clearIntervalOriginal.call(this,id)};
 const originalVisibility=Object.getOwnPropertyDescriptor(document,'visibilityState');
 const callVisibility=()=> 'visible';
 let continuing=false;
 let convertingUntil=0,yields=0;
 function traceCall(event){
  if(continuing)api.vadReport(key,new Date().toTimeString().slice(0,8)+' · '+event);
 }
 const timeoutOriginal=window.setTimeout;
 window.setTimeout=function(callback,delay,...args){
  if(continuing&&delay===0&&performance.now()<convertingUntil&&typeof callback==='function'&&
     callback.name===''&&Function.prototype.toString.call(callback).includes('[native code]')&&args.length===0){
   yields++;
   const channel=new MessageChannel();
   channel.port1.onmessage=()=>{
    channel.port1.close();channel.port2.close();callback();
   };
   channel.port2.postMessage(0);
   return -yields;
  }
  return timeoutOriginal.call(this,callback,delay,...args);
 };
 const audioBase=window.BaseAudioContext?.prototype;
 if(audioBase){
  const decode=audioBase.decodeAudioData;
  audioBase.decodeAudioData=function(...args){
   const result=decode.apply(this,args);
   if(continuing&&recorder==='stopped'&&result?.then){
    traceCall('Decoding audio');
    result.then(()=>{
     convertingUntil=performance.now()+15000;yields=0;
     traceCall('Decoded · preparing WAV');
    },()=>traceCall('Audio decode failed'));
   }
   return result;
  };
 }
 const mediaRoute=url=>{
  try{
   const u=new URL(url,location.href);
   return u.origin===location.origin&&/\/conversation-calls\/[^/]+\/media\/?$/.test(u.pathname);
  }catch{return false}
 };
 function uploadStart(){
  convertingUntil=0;
  traceCall('Sending recording · accelerated waits '+yields);
  yields=0;
 }
 const previousFetch=window.fetch;
 window.fetch=function(input,...args){
  if(!continuing||!mediaRoute(input?.url??input))return previousFetch.call(this,input,...args);
  uploadStart();
  const request=previousFetch.call(this,input,...args);
  request.then(r=>traceCall('Media response HTTP '+r.status),()=>traceCall('Media request failed'));
  return request;
 };
 const xhrOpen=XMLHttpRequest.prototype.open,xhrSend=XMLHttpRequest.prototype.send,mediaRequests=new WeakSet();
 XMLHttpRequest.prototype.open=function(method,url,...args){
  if(mediaRoute(url))mediaRequests.add(this);else mediaRequests.delete(this);
  return xhrOpen.call(this,method,url,...args);
 };
 XMLHttpRequest.prototype.send=function(...args){
  if(continuing&&mediaRequests.has(this)){
   uploadStart();
   this.addEventListener('loadend',()=>traceCall('Media response HTTP '+this.status),{once:true});
  }
  return xhrSend.apply(this,args);
 };

 window.__pastinaContinueCall=(enabled,automatic=false)=>{
  if(continuing===enabled)return;
  const previous=document.visibilityState;
  if(enabled){
   if(!callControls().end||originalVisibility?.configurable===false)return;
   Object.defineProperty(document,'visibilityState',{configurable:true,get:callVisibility});
  }else if(Object.getOwnPropertyDescriptor(document,'visibilityState')?.get===callVisibility){
   if(originalVisibility)Object.defineProperty(document,'visibilityState',originalVisibility);
   else delete document.visibilityState;
  }
  continuing=enabled;
  if(!enabled){convertingUntil=0;yields=0;}
  if(enabled){lastReport=performance.now();lastSample=quiet=samples=nativeTicks=peakGap=0;}
  if(enabled){
   const {microphone}=callControls();
   if(automatic&&!usedMic&&recentCall===2&&microphone&&!microphone.disabled)microphone.click();
   usedMic=true;
  }
  if(previous!==document.visibilityState)document.dispatchEvent(new Event('visibilitychange'));
 };
 let lastRefresh=0;
 window.__pastinaCallPulse=()=>{
  const now=performance.now();
  if(now-lastRefresh>=2000){
   lastRefresh=now;
   syncCall();
   const client=window.__MARINARA_HOST__?.queryClient;
   if(document.hidden&&recentCall&&client){
    for(const key of ['messages','status']){
     client.refetchQueries({queryKey:['conversation-calls',key],type:'active',stale:true},{cancelRefetch:false}).catch(()=>{});
    }
   }
  }
  if(continuing&&performance.now()-lastVadPulse>=105)
   for(const run of vadCallbacks.values())run(true);
  if(now-lastReport>=1000){
   const hz=1000*samples/Math.max(1,now-lastReport);
   api.vadReport(key,Date().slice(16,24)+' '+recentPhase+' · '+recorder+' · detectors '+vadCallbacks.size+' · '+hz.toFixed(1)+' Hz · native '+nativeTicks+' · longest gap '+Math.round(peakGap)+' ms · RMS '+(samples?rms.toFixed(4):'—')+' · estimated quiet '+Math.round(quiet)+' ms');
   lastReport=now;nativeTicks=samples=peakGap=0;
  }
 };
 window.__pastinaSyncCall=()=>syncCall(true);
 window.__pastinaCallAction=action=>{
  const {end,microphone}=callControls();
  if(!end)return;
  if(action==='hangup')end.click();
  else if(microphone&&!microphone.disabled&&microphone.title!=='Stop dictation'&&
          (action==='mute')===(microphone.getAttribute('aria-pressed')==='true'))microphone.click();
 };
 new MutationObserver(()=>syncCall()).observe(document.documentElement,{
  subtree:true,characterData:true,childList:true,attributes:true,attributeFilter:['title','aria-pressed','disabled']
 });
 document.addEventListener('load',()=>syncCall(),true);
 window.addEventListener('focus',window.__pastinaSyncCall);
 syncCall();
 window.MarinaraAndroid={
  getNotificationPermission:permission,requestNotificationPermission:request,
  showNotification:(...v)=>notify(...v.slice(-3)),
  saveFile(...v){
   if(window.__localData!=null)throw Error('A save dialog is already open');
   const [data,type,name]=v.slice(-3);
   window.__localData=data;
   api.save(key,String(type),String(name));
  }
 };
 if(!window.Notification){
  window.Notification=class extends EventTarget{
   static get permission(){return permission()}
   static requestPermission(){return new Promise(resolve=>{
    if(permission()==='granted'){resolve('granted');return}
    const done=e=>resolve(e.detail);
    window.addEventListener('marinara:native-notification-permission',done,{once:true});
    request();
   })}
   constructor(title,options={}){super();notify(title,options.body,options.tag)}
   close(){}
  };
 }
 class Speech extends EventTarget{
  start(){
   if(recognition)throw new DOMException('Busy','InvalidStateError');
   recognition=this;
   api.speech(key,'start',this.lang||navigator.language);
  }
  stop(){if(recognition===this)api.speech(key,'stop','')}
  abort(){if(recognition===this)api.speech(key,'abort','')}
 }
 Object.defineProperty(window,'SpeechRecognition',{value:Speech,writable:true,configurable:true});
 Object.defineProperty(window,'webkitSpeechRecognition',{value:Speech,writable:true,configurable:true});
 function speechEvent(rec,type,properties={}){
  const event=new Event(type);
  Object.assign(event,properties);
  rec.dispatchEvent(event);
  rec['on'+type]?.(event);
 }
 let speakingTile=null, speakingTimer=null;
 const tileSelector='div.grid.min-h-0.flex-1.overflow-hidden[style*="grid-template-rows"] > div:first-child.relative.flex.h-full.min-h-0.min-w-0';
 function clearSpeechGlow(){
  clearTimeout(speakingTimer);
  speakingTile?.classList.remove('pastina-dictation-speaking');
  speakingTile=null;
 }
 function showSpeechGlow(){
  if(!recognition)return;
  if(!speakingTile?.isConnected){
   const tiles=document.querySelectorAll(tileSelector);
   if(tiles.length!==1)return;
   speakingTile=tiles[0];
   if(!document.getElementById('pastina-dictation-style')){
    const style=document.createElement('style');
    style.id='pastina-dictation-style';
    style.textContent='.pastina-dictation-speaking{border-color:var(--marinara-chat-chrome-accent)!important;box-shadow:0 0 0 2px var(--marinara-chat-chrome-focus-ring)!important}';
    document.head.appendChild(style);
   }
   speakingTile.classList.add('pastina-dictation-speaking');
  }
  clearTimeout(speakingTimer);
  speakingTimer=setTimeout(clearSpeechGlow,450);
 }
 window.__speechEvent=(type)=>{
  if(type==='soundlevel'){showSpeechGlow();return;}
  if(type==='speechstart')showSpeechGlow();
  if(type==='speechend')clearSpeechGlow();
  if(recognition)speechEvent(recognition,type);
 };
 window.__speechDone=(text,error)=>{
  const rec=recognition;
  clearSpeechGlow();
  recognition=null;
  if(!rec)return;
  try{
   if(error)speechEvent(rec,'error',{error});
   else{
    const result=Object.assign([{transcript:text,confidence:1}],{isFinal:true,item:i=>result[i]});
    const results=[result];
    results.item=i=>results[i];
    speechEvent(rec,'result',{resultIndex:0,results});
   }
  }finally{speechEvent(rec,'end')}
 };
 window.__screenEnd=()=>{
  pending?.reject(new DOMException('Sharing cancelled','NotAllowedError'));pending=null;
  if(screen){for(const t of screen.getTracks()){t.stop();t.dispatchEvent(new Event('ended'))}}
  screen=null;
 };
 window.__screenFrame=data=>{
  if(!pending&&!screen)return;
  const img=new Image();
  img.onload=()=>{
   if(!pending&&!screen)return;
   if(pending){
    video=document.createElement('canvas');video.width=img.width;video.height=img.height;ctx=video.getContext('2d');
    screen=video.captureStream(4);
    const track=screen.getVideoTracks()[0],stop=track.stop.bind(track);
    track.stop=()=>{stop();api.share(key,false);screen=null};
    pending.resolve(screen);pending=null;
   }
   
    ctx.drawImage(img,0,0,video.width,video.height);
  };
  img.src='data:image/jpeg;base64,'+data;
 };
 if(navigator.mediaDevices&&HTMLCanvasElement.prototype.captureStream){
  navigator.mediaDevices.getDisplayMedia=()=>new Promise((resolve,reject)=>{
   if(screen||pending||!navigator.userActivation?.isActive){reject(new DOMException('Tap Share screen first','NotAllowedError'));return}
   pending={resolve,reject};api.share(key,true);
  });
 }
 let previousHeight=window.visualViewport?.height||window.innerHeight;
 const reveal=()=>{
  const height=window.visualViewport?.height||window.innerHeight;
  const target=document.activeElement;
  if(height<previousHeight&&target?.matches('input,textarea,[contenteditable=true]')){
   requestAnimationFrame(()=>{
    const rect=target.getBoundingClientRect();
    if(rect.bottom>height+(window.visualViewport?.offsetTop||0))target.scrollIntoView({block:'nearest',inline:'nearest'});
   });
  }
  previousHeight=height;
 };
 window.visualViewport?.addEventListener('resize',reveal);
 window.addEventListener('resize',reveal);
 window.dispatchEvent(new Event('marinara:android-bridge-ready'));
})
