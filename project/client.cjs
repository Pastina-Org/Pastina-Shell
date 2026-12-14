const fs=require('node:fs'),path=require('node:path');
module.exports=async function(work,bin,run){
 const root=work+'/ui',client=root+'/packages/client',out=work+'/client';
 const mkdir=p=>fs.mkdirSync(p,{recursive:true});
 const input=fs.createReadStream(__dirname+'/ui.gz').pipe(require('node:zlib').createGunzip());
 for await(const line of require('node:readline').createInterface({input})){
  const entry=JSON.parse(line);
  if(Array.isArray(entry)){
   const file=root+'/'+entry[0];mkdir(path.dirname(file));fs.writeFileSync(file,Buffer.from(entry[1],'base64'));
  }else for(const [name,target] of Object.entries(entry)){
   mkdir(path.dirname(root+'/'+name));fs.symlinkSync(target,root+'/'+name);
  }
 }
 const base='packages/client';
 fs.cpSync(base+'/src',client+'/src',{recursive:true});
 fs.copyFileSync(base+'/tsconfig.json',client+'/tsconfig.json');
 mkdir(client+'/node_modules/@marinara-engine');
 fs.symlinkSync(path.resolve('packages/shared'),client+'/node_modules/@marinara-engine/shared');
 fs.cpSync(base+'/dist',out,{recursive:true});
 const dest=out+'/assets/pastina';
 fs.rmSync(dest,{recursive:true,force:true});mkdir(dest);
 function edit(file,pattern,value){
  const p=client+'/src/'+file,s=fs.readFileSync(p,'utf8');
  if(!pattern.test(s))throw Error('Unsupported client source: '+file);
  fs.writeFileSync(p,s.replace(pattern,value));
 }
 const icons={};
 for(const file of fs.readdirSync(client+'/src/assets/provider-icons').filter(f=>/\.(svg|png)$/.test(f))){
  fs.copyFileSync(client+'/src/assets/provider-icons/'+file,dest+'/'+file);
  icons['../../assets/provider-icons/'+file]='/assets/pastina/'+file;
 }
 edit('components/connections/ProviderIcon.tsx',/import\.meta\.glob<string>\([\s\S]*?\}\)/,JSON.stringify(icons));
 fs.copyFileSync(client+'/src/localization/locales/en.json',dest+'/en.json');
 edit('localization/locale-loader.ts',/const englishAsset =[\s\S]*?;/,'const englishAsset = async () => "/assets/pastina/en.json";');
 edit('components/chat/WeatherEffects.tsx',/new URL\("\.\.\/\.\.\/workers\/weather-effects.worker.ts", import.meta.url\)/,'"/assets/pastina/weather-effects.worker.js"');
 let commit=null;
 try{commit=JSON.parse(fs.readFileSync('packages/server/dist/config/build-meta.json')).commit}catch{}
 run(bin,['src/main.tsx','src/workers/weather-effects.worker.ts','--bundle','--format=esm','--splitting','--target=es2022','--minify','--outbase=src','--entry-names=[name]','--outdir='+dest,'--jsx=automatic','--loader:.css=empty','--define:import.meta.env.DEV=false','--define:import.meta.env.VITE_MARINARA_LITE="true"','--define:__MARINARA_BUILD_COMMIT__='+JSON.stringify(commit??null)],client);
 const entry=out+'/index.html',html=fs.readFileSync(entry,'utf8');
 const tag=/<script type="module"[^>]*src="\/assets\/(?:index-[^"]+|pastina\/main)\.js[^"]*"[^>]*><\/script>/;
 if(!tag.test(html))throw Error('Unknown client entry');
 const css=fs.readdirSync(out+'/assets').filter(f=>f.endsWith('.css')&&!html.includes('/assets/'+f)).map(f=>'<link rel="stylesheet" href="/assets/'+f+'">').join('');
 fs.writeFileSync(entry,html.replace(/<link rel="modulepreload"[^>]*>/g,'').replace(tag,css+'<script type="module" src="/assets/pastina/main.js?v='+Date.now()+'"></script>'));
 for(const ext of ['.br','.gz'])fs.rmSync(entry+ext,{force:true});
}
