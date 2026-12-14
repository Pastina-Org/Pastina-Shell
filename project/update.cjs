const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const tar=require('./tar.cjs');
const {pipeline}=require('node:stream/promises');
const {spawnSync}=require('node:child_process');
const repo='pasta-devs/marinara-engine';
const base='https://ghcr.io/v2/'+repo+'/';
const hex=/^sha256:[a-f0-9]{64}$/;
const stable=/^\d+\.\d+\.\d+$/;
const sha=b=>'sha256:'+crypto.createHash('sha256').update(b).digest('hex');
function newer(a,b){
 if(!stable.test(a)||!stable.test(b))throw Error('Unrecognized release version');
 const av=a.split('.').map(Number),bv=b.split('.').map(Number);
 return (av[0]-bv[0]||av[1]-bv[1]||av[2]-bv[2])>0;
}
async function request(url,headers={},ms=30000){
 const response=await fetch(url,{headers:{'User-Agent':'Marinara-Local-Android',...headers},signal:AbortSignal.timeout(ms)});
 if(!response.ok||!response.url.startsWith('https:'))throw Error('Release request failed ('+response.status+')');
 return response;
}
async function json(url,headers,expected,ms){
 const body=Buffer.from(await (await request(url,headers,ms)).arrayBuffer());
 if(expected&&sha(body)!==expected)throw Error('Release metadata digest mismatch');
 return JSON.parse(body);
}
async function download(url,headers,file,digest){
 const hash=crypto.createHash('sha256');
 const response=await request(url,headers,900000);
 await pipeline(response.body,async function*(chunks){
  for await(const chunk of chunks){hash.update(chunk);yield chunk}
 },fs.createWriteStream(file,{flags:'wx'}));
 if(digest&&'sha256:'+hash.digest('hex')!==digest)throw Error('Layer verification failed');
}
function selection(manifest,config,version){
 const labels=config.config.Labels;
 const commit=labels['org.opencontainers.image.revision'];
 if(!/^[0-9a-f]{40}$/.test(commit)||labels['org.opencontainers.image.version']!==version+'-lite'||config.architecture!=='arm64')throw Error('Invalid release identity');
 const history=config.history.filter(h=>!h.empty_layer);
 if(history.length!==manifest.layers.length)throw Error('Unexpected image layout');
 const indexes=history.flatMap((h,i)=>/node_modules\.tar|COPY .*package\.json|COPY .*packages\/(server|shared|client)\/dist/.test(h.created_by)?[i]:[]);
 if(indexes.length<5)throw Error('Incomplete engine release');
 return {commit,indexes};
}
function extract(file,dir,source){
 const links=[];
 tar.x({file,cwd:dir,strip:1,sync:true,strict:true,noChmod:true,preserveOwner:false,
  filter(name,entry){
   const rel=name.split('/').slice(1).join('/');
   if(!rel||rel.startsWith('/')||rel.split('/').includes('..'))return false;
   if(source){
    if(!/^(scripts\/|packages\/(client|server|shared)\/(src\/|scripts\/|tsconfig.json$)|pnpm-lock.yaml$|LICENSE$)/.test(rel))return false;
   }else if(!name.startsWith('app/')||!/^([.]pnpm\/|node_modules\/|package.json$|pnpm-workspace.yaml$|packages\/(server|shared|client)\/(dist\/|node_modules\/|package.json$))/.test(rel))return false;
   if(/(claude-agent-sdk-linux-|sharp-(libvips-)?linux-|canvas-linux-|[.]node$|[.]so(\.|$)|[.]map$|[.]d[.]ts$)/.test(rel))return false;
   if(entry.type==='SymbolicLink'){
    const link=entry.linkpath;
    if(path.isAbsolute(link)||!path.resolve(dir,path.dirname(rel),link).startsWith(path.resolve(dir)+'/'))throw Error('Unsafe dependency link');
    links.push([rel,link]);return false;
   }
   return ['Directory','File','OldFile'].includes(entry.type);
  }
 });
 for(const [rel,target] of links){
  const dest=path.join(dir,rel);
  fs.mkdirSync(path.dirname(dest),{recursive:true});
  fs.symlinkSync(target,dest);
 }
}
function verify(next,version){
 for(const name of ['','packages/shared/','packages/server/','packages/client/']){
  if(JSON.parse(fs.readFileSync(path.join(next,name+'package.json'))).version!==version)throw Error('Mixed package versions');
 }
 for(const f of ['client/dist/index.html','shared/dist/index.js','server/dist/index.js','server/dist/services/professor-mari/workspace-shell-sandbox.js','server/src/index.ts'])fs.accessSync(path.join(next,'packages',f));
 const check=spawnSync(process.execPath,['-e',"for(const m of ['fastify','@fastify/cors','@img/sharp-wasm32/package'])require.resolve(m);import('./dist/services/professor-mari/workspace-shell-sandbox.js').then(m=>{if(!m.spawnWorkspaceSandboxedShell)process.exit(1)})"],{cwd:path.join(next,'packages/server'),timeout:30000,stdio:'inherit'});
 if(check.status!==0)throw Error('Release requires a newer Android build');
}
function swap(home,next){
 const live=path.join(home,'engine'),old=path.join(home,'previous');
 fs.rmSync(old,{recursive:true,force:true});
 fs.renameSync(live,old);
 try{fs.renameSync(next,live)}catch(e){fs.renameSync(old,live);throw e}
}
async function update(home){
 const live=path.join(home,'engine'),next=path.join(home,'incoming'),file=path.join(home,'update.part');
 const current=JSON.parse(fs.readFileSync(path.join(live,'package.json'))).version;
 const release=await json('https://api.github.com/repos/'+repo+'/releases/latest',{},null,6500);
 const version=release.tag_name.replace(/^v/,'');
 if(!newer(version,current))return;
 console.log('Downloading Marinara '+version);
 const scope='repository:'+repo+':pull';
 const {token}=await json('https://ghcr.io/token?service=ghcr.io&scope='+scope);
 const headers={Authorization:'Bearer '+token,Accept:'application/vnd.oci.image.index.v1+json, application/vnd.oci.image.manifest.v1+json'};
 const index=await json(base+'manifests/'+version+'-lite',headers);
 const digest=index.manifests.find(m=>m.platform.os==='linux'&&m.platform.architecture==='arm64')?.digest;
 if(!hex.test(digest))throw Error('No ARM64 release');
 const manifest=await json(base+'manifests/'+digest,headers,digest);
 const config=await json(base+'blobs/'+manifest.config.digest,headers,manifest.config.digest);
 const {commit,indexes}=selection(manifest,config,version);
 fs.rmSync(next,{force:true,recursive:true});fs.mkdirSync(next);
 fs.rmSync(file,{force:true});
 try{
  for(const i of indexes){
   const layer=manifest.layers[i];
   if(!hex.test(layer.digest))throw Error('Invalid layer');
   await download(base+'blobs/'+layer.digest,headers,file,layer.digest);
   extract(file,next,false);fs.unlinkSync(file);
  }
  await download('https://codeload.github.com/'+repo+'/tar.gz/'+commit,{},file);
  extract(file,next,true);
  for(const f of ['native.json','cert.pem','.installed'])fs.copyFileSync(path.join(live,f),path.join(next,f));
  verify(next,version);
  swap(home,next);
  console.log('Installed Marinara '+version);
 }finally{fs.rmSync(file,{force:true});fs.rmSync(next,{recursive:true,force:true})}
}
module.exports={selection,extract,verify,newer,swap,update};
if(require.main===module)update(__dirname).catch(e=>{console.error(e.message);process.exitCode=1});
