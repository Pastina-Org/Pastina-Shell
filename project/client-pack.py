from pathlib import Path
import json,gzip,base64,os
root=Path('upstream').resolve()
inputs=json.load(open('uimeta.json'))['inputs']
files=set()
dirs=set()
for k in inputs:
 if not k.startswith('upstream/.pnpm/'):continue
 f=Path(k).resolve()
 files.add(f)
 dirs.add(root/'.pnpm'/f.relative_to(root/'.pnpm').parts[0]/'node_modules')
 for p in f.parents:
  if p==root:break
  if (p/'package.json').is_file():files.add(p/'package.json')
links={}
for d in dirs|{root/'packages/client/node_modules',root/'node_modules',root/'.pnpm/node_modules'}:
 if not d.exists():continue
 for p in list(d.glob('*'))+list(d.glob('@*/*')):
  if p.is_symlink() and any(x==p.resolve() or x in p.resolve().parents for x in dirs):
   links[str(p.relative_to(root))]=os.path.relpath(p.resolve(),p.parent)
with gzip.open('assets/ui.gz','wt',compresslevel=4) as out:
 for p in sorted(files):out.write(json.dumps([str(p.relative_to(root)),base64.b64encode(p.read_bytes()).decode()])+'\n')
 out.write(json.dumps(links)+'\n')
