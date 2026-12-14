from pathlib import Path as P
import os,shutil,json,re,subprocess
u=P('upstream').resolve()
stage=P('stage').resolve()
shutil.rmtree(stage,ignore_errors=True)
stage.mkdir()
def copy(p):
 dest=stage/p.relative_to(u)
 dest.parent.mkdir(parents=True,exist_ok=True)
 if p.is_dir():shutil.copytree(p,dest,ignore=shutil.ignore_patterns('*.map','*.d.ts','*.node','*.dll','*.dylib','*.exe','*.so','*.a'),symlinks=True,copy_function=os.link)
 else:shutil.copyfile(p,dest)
seen=set()
def deps(root,top=False):
 if root in seen:return
 seen.add(root)
 for p in root.iterdir():
  if p.name.startswith('.'):continue
  if p.name.startswith('@') and p.is_dir() and not p.is_symlink():deps(p,top);continue
  if p.name in ['onnxruntime-node','typescript','tsx'] or '@types'==p.parent.name or p.name.startswith(('sharp-linux','sharp-libvips','claude-agent-sdk-linux','canvas-linux','sqlite-linux')):continue
  if p.is_symlink():
   target=p.resolve()
   if not target.exists():continue
   dest=stage/p.relative_to(u)
   dest.parent.mkdir(parents=True,exist_ok=True)
   dest.symlink_to(os.path.relpath(target,p.parent))
   if target.is_relative_to(u/'.pnpm'):
    deps(next(x for x in target.parents if x.name=='node_modules'))
  elif not top:copy(p)
for f in ['package.json','LICENSE','pnpm-workspace.yaml','pnpm-lock.yaml','scripts']:copy(u/f)
for name in ['server','shared','client']:
 p=u/'packages'/name
 for f in ['package.json','dist','src','scripts','tsconfig.json']:
  if (p/f).exists():copy(p/f)
 if name!='client':deps(p/'node_modules',True)
prefix=P('root/data/data/com.termux/files/usr')
lib=P('lib/arm64-v8a')
lib.mkdir(parents=True,exist_ok=True)
links={}
def native(p,name):
 if name in links:return
 dest='libm'+str(len(links))+'.so'
 links[name]=dest
 shutil.copyfile(p,lib/dest)
 for dep in re.findall(r'Shared library: \[(.*?)\]',subprocess.check_output(['readelf','-d',p],text=True)):
  if dep not in ['libc.so','libdl.so','libm.so','liblog.so']:native(prefix/'lib'/dep,dep)
for name in ['node','bash']:native(prefix/'bin'/name,name)
(stage/'native.json').write_text(json.dumps(links))
shutil.copyfile(prefix/'etc/tls/cert.pem',stage/'cert.pem')
if (prefix/'share/doc').exists():shutil.copytree(prefix/'share/doc',stage/'licenses',symlinks=False,ignore_dangling_symlinks=True)
print(links)
