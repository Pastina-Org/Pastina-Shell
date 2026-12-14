const fs=require('node:fs');
const path=require('node:path');
const {spawnSync}=require('node:child_process');
const {pathToFileURL}=require('node:url');
const ui=process.argv[3]==='client';
const packages=['shared','server'];
const workspace=path.resolve('.local-build');
function run(command,args,cwd){
 const child=spawnSync(command,args,{cwd,stdio:'inherit',env:{...process.env,GOMAXPROCS:'2',GOMEMLIMIT:'384MiB'}});
 if(child.error)throw child.error;
 if(child.status!==0)throw Error(path.basename(command)+' failed: '+(child.signal||child.status));
}
function sources(root){
 return fs.readdirSync(root,{recursive:true,withFileTypes:true})
  .filter(e=>e.isFile()&&e.name.endsWith('.ts')&&!/\.(test|d)\.ts$/.test(e.name))
  .map(e=>path.join(e.parentPath,e.name));
}
function clean(p){fs.rmSync(p,{recursive:true,force:true})}
function restore(){
 if(!fs.existsSync(workspace+'/pending'))return;
 for(const name of ["client","server","shared"]){
  const dest='packages/'+name+'/dist',old=workspace+'/old-'+name;
  if(fs.existsSync(old)){clean(dest);fs.renameSync(old,dest)}
 }
 clean(workspace);
}
async function rebuild(){
 restore();
 clean(workspace);
 fs.mkdirSync(workspace);

 console.log('Generating shared registries');
 run(process.execPath,['scripts/generate-feature-registries.mjs'],'packages/shared');
 for(const name of packages){
  const root=path.resolve('packages',name),out=workspace+'/'+name;
  const files=sources(root+'/src');
  if(!files.length)throw Error('No TypeScript sources for '+name);
  console.log('Compiling '+name+' ('+files.length+' files)');
  run(process.argv[2],[...files,'--outbase=src','--outdir='+out,'--platform=node','--target=es2022','--format=esm','--log-level=error','--tsconfig-raw={"compilerOptions":{"isolatedModules":true}}'],root);
  fs.accessSync(out+'/index.js');
 }
 const server='packages/server';
 fs.cpSync(server+'/src/assets',workspace+'/server/assets',{recursive:true});
 fs.copyFileSync(server+'/src/db/default-preset.json',workspace+'/server/db/default-preset.json');
 fs.accessSync(workspace+'/server/services/professor-mari/workspace-shell-sandbox.js');
 fs.accessSync(workspace+'/shared/constants/defaults.js');
 fs.writeFileSync(workspace+'/pending','1');
 try{
  for(const name of packages){
   const dest='packages/'+name+'/dist';
   if(fs.existsSync(dest))fs.renameSync(dest,workspace+'/old-'+name);
   fs.renameSync(workspace+'/'+name,dest);
  }

  const meta=await import(pathToFileURL(path.resolve(server,'scripts/write-build-meta.mjs')));
  meta.writeBuildMeta();
  if(ui){
   console.log('Compiling the interface');
   await require('./client.cjs')(workspace,process.argv[2],run);
   fs.renameSync('packages/client/dist',workspace+'/old-client');
   fs.renameSync(workspace+'/client','packages/client/dist');
  }
  console.log('Build complete. Waiting for server startup.');
 }catch(e){restore();throw e}
}
if(process.argv[2]==='restore')restore();
else rebuild().catch(e=>{console.error(e);process.exitCode=1});
