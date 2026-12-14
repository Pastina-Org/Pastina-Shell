const fs=require("fs"),home=process.env.HOME
const read=p=>{try{return fs.readFileSync(p,"utf8")}catch{return ""}}
const field=(s,k)=>s.split("\n").find(l=>l.startsWith(k+":"))?.split(":")[1].trim()||"?"
const mib=v=>parseInt(v)>=0?Math.round(parseInt(v)/1024):"?"
const wait=n=>new Promise(r=>setTimeout(r,n))
const start=performance.now(),prev=new Map()
function scan(){
 const models=[],rows=[],now=performance.now()
 for(const id of fs.readdirSync("/proc")){
  if(!/^\d+$/.test(id)||+id===process.pid)continue
  const base="/proc/"+id+"/",args=read(base+"cmdline").split("\0")
  const model=/\/(llama-server|libpastina-llama.so)$/.test(args[0])
  if(!model&&!/\/(node|libnode.so)$/.test(args[0]))continue
  const s=read(base+"status")
  if(parseInt(field(s,"Uid"))!==process.getuid())continue
  const a=read(base+"stat").split(") ").pop().split(" ")
  if(a.length<20)continue
  const ticks=+a[11]+ +a[12],key=id+"-"+a[19],old=prev.get(key)
  const cpu=old?Math.round(1000*(ticks-old.ticks)/(now-old.now))+"%":"?"
  prev.set(key,{now,ticks})
  rows.push((model?"llama":"node")+" pid="+id+" parent="+a[1]+" state="+a[0]+" nice="+a[16]+" threads="+a[17]+" cores="+field(s,"Cpus_allowed_list")+" CPU="+cpu+" RSS="+mib(field(s,"VmRSS"))+" swap="+mib(field(s,"VmSwap"))+" majorFaults="+a[9])
  if(model)models.push({args,key})
 }
 const m=read("/proc/meminfo")
 console.log(Math.round((now-start)/1000)+"s available="+mib(field(m,"MemAvailable"))+" MiB lowMemPSI10="+(read("/proc/pressure/memory").match(/some avg10=([\d.]+)/)?.[1]||"?"))
 console.log(rows.join("\n")||"No matching process visible")
 return models
}
async function run(){
 console.log("Pastina | memory in MiB, CPU approx. 100% per core, ? unavailable")
 let models=scan()
 await wait(1500)
 models=scan()
 if(models.length!==1)return console.log("Visible llama processes:",models.length,"| no request sent")
 const {args,key}=models[0],value=k=>args[args.indexOf(k)+1],port=Number(value("--port"))
 if(value("--host")!=="127.0.0.1"||!Number.isInteger(port)||port<1024||port>65535||args[0]!==home+"/bin/llama-server")return console.log("Unrecognized launch, skipped")
 const request=async(route,options={},ms=4000)=>{
  const r=await fetch("http://127.0.0.1:"+port+route,{...options,redirect:"error",signal:AbortSignal.timeout(ms)})
  if(!r.ok)throw Error(route+" HTTP "+r.status)
  return r.json()
 }
 const timer=setInterval(scan,5000)
 try{
  await request("/health")
  const slots=await request("/slots")
  if(!Array.isArray(slots)||!slots.length||slots.some(s=>s.is_processing!==false))return console.log("Busy or unknown slot state, skipped")
  const check=scan()
  if(check.length!==1||check[0].key!==key)return console.log("Runtime changed, skipped")
  const before=performance.now()
  console.log("Testing one short prompt directly, 45 second limit")
  const r=await request("/completion",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({prompt:"The capital of France is",n_predict:8,temperature:0,cache_prompt:false,stream:false})},45000)
  console.log("Elapsed ms",Math.round(performance.now()-before),"predicted",r.tokens_predicted,"timings",JSON.stringify(r.timings))
 }finally{clearInterval(timer);scan()}
}
run().catch(e=>console.log("Probe stopped",e.name,e.message,e.cause?.code||"")).finally(()=>console.log("End Pastina report"))
