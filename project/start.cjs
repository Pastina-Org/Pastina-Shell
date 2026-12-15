const os=require("node:os");
try{os.networkInterfaces()}catch{
 os.networkInterfaces=()=>({lo:[{address:'127.0.0.1',internal:true,family:'IPv4',netmask:'255.0.0.0',cidr:'127.0.0.1/8',mac:'00:00:00:00:00:00'}]});
 require('node:module').syncBuiltinESMExports();
}
if(require('node:worker_threads').isMainThread && process.env.APP_READY){
 const fs=require('node:fs'), crypto=require('node:crypto');
 const originScope=new (require('node:async_hooks').AsyncLocalStorage)();
 const awayLog=(event)=>console.log('[Pastina Away]',new Date().toISOString(),event);
 globalThis[Symbol.for('pastina.away.run')]=async (generate,args)=>{
  awayLog('server scheduler started generation');
  try{
   const ok=await originScope.run('server',()=>generate(...args));
   awayLog(ok?'server generation completed':'server generation returned without a message');
   return ok;
  }catch(error){awayLog('server generation threw');throw error}
 };
 let lastBeat=Date.now();
 setInterval(()=>{
  const now=Date.now();
  awayLog('server heartbeat elapsed='+String(now-lastBeat)+'ms');
  lastBeat=now;
 },600000).unref();
 globalThis[Symbol.for('pastina.reply')]=(input,message,character,mode)=>{
  try{
   const detailed=fs.existsSync(require("node:path").join(require("node:path").dirname(process.env.APP_READY),"pastina-detailed"));
   if(!detailed&&input.autonomous!==true)return;
   if(!message?.id||input.impersonate||input.regenerateMessageId||mode==='game')return;
   const raw=String(message.content||'');
   const plain=raw.replace(/<think\b[^>]*>[\s\S]*?<\/think>/gi,'').replace(/<[^>]*>/g,' ').replace(/\s+/g,' ').trim();
   const data={id:message.id,chat:input.chatId,name:character?.name?.slice(0,100)||'Character',
    conversation:mode==="conversation",auto:input.autonomous===true,source:originScope.getStore()||"UI",avatar:character?.avatarPath||'',
    preview:detailed?(plain.length>180?plain.slice(0,179)+'…':plain):''};
   const path=require('node:path');
   const dest=path.join(path.dirname(process.env.APP_READY),'reply-'+crypto.randomBytes(16).toString('hex'));
   fs.writeFileSync(dest+'.tmp',JSON.stringify(data),{flag:'wx',mode:0o600});
   if(data.auto)awayLog(data.source+" saved autonomous message and handed event to Android");
   fs.renameSync(dest+'.tmp',dest);
   setTimeout(()=>fs.rmSync(dest,{force:true}),15000).unref();
  }catch{if(input.autonomous===true)awayLog("autonomous notification handoff failed")}
 };
 globalThis[Symbol.for("pastina.scheduler")]=(app,generate)=>{
  const path=require("node:path"),dir=path.dirname(process.env.APP_READY);
  const request=path.join(dir,"debug-request"),result=path.join(dir,"debug-result");
  try{
   const watcher=fs.watch(dir,{persistent:false},async(event,file)=>{
    if(file!=="debug-request"||event!=="rename"||!fs.existsSync(request))return;
    try{
     const [id,chat]=fs.readFileSync(request,"utf8").split(" ");
     fs.unlinkSync(request);
     if(!/^[a-f0-9-]{36}$/.test(id)||!/^[-a-zA-Z0-9_]{1,128}$/.test(chat))return;
     const status=await generate(chat).catch(()=>"Scheduler failed");
     fs.writeFileSync(result+".tmp",id+" "+status);
     fs.renameSync(result+".tmp",result);
    }catch{}
   });
   watcher.on("error",()=>watcher.close());
   app.addHook("onClose",async()=>watcher.close());
  }catch{}
 };
 globalThis[Symbol.for("pastina.away.streaming")]=()=>
  !fs.existsSync(path.join(path.dirname(process.env.APP_READY),"pastina-no-stream"));
 globalThis[Symbol.for("pastina.away.stage")]=(stage,input,text)=>{
  if(input.autonomous)awayLog((originScope.getStore()||"UI")+" "+stage+" streaming="+input.streaming+" visibleChars="+text.trim().length);
 };
 const whisper=require('./whisper.cjs')(process.cwd());
 console.log('[Pastina] Local Whisper WASM '+(whisper?'available':'unavailable'));
 const {pathToFileURL}=require('node:url');
 const path=require('node:path');
 const gateway=pathToFileURL(fs.realpathSync(path.join(__dirname,'gateway.mjs'))).href;
 const sandboxFile=pathToFileURL(fs.realpathSync('dist')).href+'/services/professor-mari/workspace-shell-sandbox.js';
 const commandsFile=pathToFileURL(fs.realpathSync('dist')).href+'/services/professor-mari/workspace-commands.js';
 const children=new Set();
 const warning="Professor Mari shell commands are disabled because no supported OS sandbox is available on android.";
 const alternative="Use Professor Mari's structured read, grep, find, ls, edit, write, copy, move, remove, and app_data tools instead.";
 const off="If you’re using an independent Android shell such as Pastina Shell, Bash access may be available separately. In Pastina Shell, open the utility dock → Developer tools (<>) → Professor Mari’s Bash access → Enable. This lets Mari run shell commands with Pastina’s permissions for this session. Access resets when the server restarts.";
 const on="Pastina Shell’s separate Bash access is enabled for this session without an OS sandbox.";
 const control={enabled:false,children,off,on,warning,alternative};
 globalThis[Symbol.for('local.marinara.control')]=control;
 require('node:module').registerHooks({
  resolve(id,ctx,next){
   const result=next(id,ctx);
   if(result.url.endsWith(sandboxFile)&&ctx.parentURL!==gateway)return {url:gateway,shortCircuit:true};
   return result;
  },
  load(url,ctx,next){
   const result=next(url,ctx);
   if(url.endsWith('/services/conversation/server-autonomous-scheduler.service.js')&&result.source!=null){
    const code=Buffer.from(result.source).toString('utf8');
    const marker='scheduleNext(SERVER_AUTONOMOUS_INITIAL_DELAY_MS);';
    if(!code.includes(marker)||!code.includes('const generateAutonomousMessage ='))return result;
    const install=`
      globalThis[Symbol.for("pastina.scheduler")](app,async chatId=>{
       const chat=await chats.getById(chatId);
       if(chat?.mode!=="conversation")return "Select a conversation";
       const meta=parseMetadata(chat.metadata);
       if(meta.multiplayer||meta.internalAssistant)return "Choose a private character chat";
       const ids=typeof chat.characterIds==="string"?JSON.parse(chat.characterIds):chat.characterIds;
       const character=ids?.[0];
       if(!character)return "No character";
       const presence=await chats.resolveConversationPresenceState(chatId);
       const activity=await import("./autonomous.service.js");
       if(activity.getActivityState(chatId)?.generationInProgressSince)return "Chat busy";
       const claim=activity.markGenerationInProgress(chatId);
       try{
        const ok=await generateAutonomousMessage(chatId,character,presence.schedules[character]??null,meta,claim);
        return ok?"ok":"Skipped or failed. Check cooldown and logs.";
       }finally{clearGenerationInProgress(chatId,claim);}
      });
    `;
    const declaration='const generateAutonomousMessage =';
    const wrap='const generateAutonomousMessage = (...args) => globalThis[Symbol.for("pastina.away.run")](pastinaGenerateAutonomousMessage,args);\n';
    awayLog('server scheduler diagnostics connected');
    const scheduler=code.replace(/(url:\s*["']\/api\/generate["'][^;]*?streaming:\s*)false\b/,(_,prefix)=>
     prefix+'globalThis[Symbol.for("pastina.away.streaming")]()');
    awayLog(scheduler===code?"scheduler streaming override unavailable":"scheduler follows UI streaming preference");
    return {...result,source:scheduler.replace(declaration,wrap+'const pastinaGenerateAutonomousMessage =').replace(marker,()=>install+marker)};
   }
   if(url.endsWith('/routes/generate.routes.js')&&result.source!=null){
    const code=Buffer.from(result.source).toString('utf8');
    const hook=/publishReplyPushNotification\s*\(\s*app\.db,/;
    console.log('[Pastina] Reply notifications:',hook.test(code)?'connected':'unsupported engine version');
    const instrumented=code.replace("const inlineThinking = extractLeadingThinkingBlocks(fullResponse,",match=>
     'globalThis[Symbol.for("pastina.away.stage")]("before processing",input,fullResponse);'+match);
    return {...result,source:instrumented.replace(hook,match=>
     "globalThis[Symbol.for('pastina.reply')]?.(input,savedMsg,charInfo.find(c=>c.id===targetCharId),chatMode);"+match)};
   }
   if(!url.endsWith(sandboxFile)&&!url.endsWith(commandsFile))return result;
   if(result.source==null)return result;
   let source=Buffer.from(result.source).toString('utf8');
   if(url.endsWith(sandboxFile)){
    const old='Professor Mari shell commands are disabled because no supported OS sandbox is available on ${process.platform}.';
    const message='${globalThis[Symbol.for("local.marinara.control")].enabled ? globalThis[Symbol.for("local.marinara.control")].on : globalThis[Symbol.for("local.marinara.control")].off}';
    console.warn('[Pastina] Android Bash status message:',source.includes(old)?'installed':'upstream wording changed');
    source=source.replaceAll(old,()=>old+'\\n\\n'+message);
   }else{
    source=source.replaceAll('Sandbox: ${sandboxed.backend} (network denied; writes confined to workspace)','Sandbox: ${sandboxed.backend}');
   }
   return {...result,source};
  }
 });
 function toggle(value){
  control.enabled=value==='enable';
  if(!control.enabled){
   for(const child of children){
    try{process.kill(-child.pid,'SIGKILL')}catch{}
   }
  }
 }
 const lines=require('node:readline').createInterface({input:process.stdin});
 async function notificationAction(line){
  let command;
  try{command=JSON.parse(line)}catch{return}
  const {id,chat,action,text}=command||{};
  if(typeof id!=="string"||!(/^[a-f0-9-]{36}$/).test(id)||typeof chat!=="string"||!(/^[A-Za-z0-9_-]{1,128}$/).test(chat))return;
  if(action!=="reply"&&action!=="disable")return;
  if(action==="reply"&&(typeof text!=="string"||!text.trim()))return;
  let error="Could not confirm the action. Check the chat before retrying.";
  try{
   const disable=action==="disable";
   const route=disable?"/chats/"+encodeURIComponent(chat)+"/metadata":"/generate";
   const body=disable?{autonomousMessages:false}:{
    chatId:chat,connectionId:null,streaming:globalThis[Symbol.for("pastina.away.streaming")](),
    userMessage:text,submissionId:id
   };
   const response=await fetch("http://127.0.0.1:"+process.env.PORT+"/api"+route,{
    method:disable?"PATCH":"POST",
    redirect:"error",
    signal:AbortSignal.timeout(disable?10000:175000),
    headers:{"Content-Type":"application/json","x-marinara-csrf":"1","x-marinara-android-secret":process.env.MARINARA_ANDROID_SECRET},
    body:JSON.stringify(body)
   });
   if(response.ok&&disable){
    const updated=await response.json();
    const metadata=typeof updated.metadata==="string"?JSON.parse(updated.metadata):updated.metadata;
    if(metadata?.autonomousMessages===false)error="";
   }else if(response.ok){
    let buffer="",saved=false,failed=false;
    for await(const chunk of response.body.pipeThrough(new TextDecoderStream())){
     buffer+=chunk;
     const entries=buffer.split("\n");
     buffer=entries.pop();
     for(const entry of entries){
      if(!entry.startsWith("data:"))continue;
      const data=entry.slice(5).trim();
      if(!data||data==="[DONE]")continue;
      const event=JSON.parse(data);
      if(event.type==="message_saved"&&event.data?.role==="user")error="Your message was saved. Open the chat to check the reply.";
      if(event.type==="message_saved"&&event.data?.role==="assistant"||event.type==="done"&&event.data?.messageId)saved=true;
      if(event.type==="error"||event.type==="generation_discarded")failed=true;
     }
    }
    if(saved&&!failed)error="";
   }else{
    await response.body?.cancel();
   }
  }catch{}
  const result=path.join(path.dirname(process.env.APP_READY),"notification-result");
  try{
   fs.writeFileSync(result+".tmp",JSON.stringify({id,error}));
   fs.renameSync(result+".tmp",result);
  }catch{}
 }
 lines.on("line",line=>{
  if(line.startsWith("notification "))void notificationAction(line.slice("notification ".length));
  else toggle(line);
 });
 lines.on('close',()=>{toggle('disable');process.kill(process.pid,'SIGTERM')});
 const key=Buffer.from(process.env.MARINARA_ANDROID_SECRET,'hex');
 const sign=value=>crypto.createHmac('sha256',key).update(value).digest('hex');
 const post=(route,body)=>fetch('http://127.0.0.1:'+process.env.PORT+'/api/android-auth/'+route,{
  method:'POST',redirect:'manual',signal:AbortSignal.timeout(4000),
  headers:{'Content-Type':'application/json'},body:JSON.stringify(body)
 });
 const ready=process.env.APP_READY;
 console.error("[Pastina] Marinara server PID "+process.pid+" started "+new Date().toISOString());
 async function authenticate(){
  try{
   const clientNonce=crypto.randomBytes(32).toString('hex');
   const {serverNonce,proof}=await (await post('challenge',{clientNonce})).json();
   if(proof!==sign('server:'+clientNonce+':'+serverNonce))throw Error('Authentication failed');
   const response=await post('session',{clientNonce,serverNonce,proof:sign('client:'+clientNonce+':'+serverNonce)});
   const token=response.headers.get('set-cookie')?.match(/MarinaraAndroidSession=([0-9a-f]{64})/);
   if(!token)throw Error('Missing session');
   fs.writeFileSync(ready+'.tmp',token[1],{mode:0o600});
   fs.renameSync(ready+'.tmp',ready);
   setTimeout(authenticate,8*3600000).unref();
  }catch(error){
   if(error.cause?.code!=='ECONNREFUSED')console.error('Local sign-in:',error.message);
   setTimeout(authenticate,1200).unref();
  }
 }
 setTimeout(authenticate,700).unref();
}
