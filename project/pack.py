from pathlib import Path
import zipfile,os,json
Path('assets').mkdir(exist_ok=True)
links={}
with zipfile.ZipFile('assets/engine.zip','w',zipfile.ZIP_DEFLATED,compresslevel=2) as z:
 for root,dirs,files in os.walk('stage'):
  for f in dirs+files:
   path=Path(root)/f
   name=str(path.relative_to('stage'))
   if path.is_symlink():
    assert path.resolve().is_relative_to(Path('stage').resolve()) and path.exists(),name
    links[name]=os.readlink(path)
   elif path.is_file():z.write(path,name)
 z.writestr('links.json',json.dumps(links))

pino = Path('stage/packages/server/node_modules/pino-pretty')
assert pino.is_symlink() and pino.exists()
stage = Path('stage').resolve()
pending = [pino.absolute()]
seen = set()
with zipfile.ZipFile('assets/package-dependency.zip','w',zipfile.ZIP_DEFLATED) as z:
 dependency_links = {}
 while pending:
  path = pending.pop()
  if path in seen:continue
  seen.add(path)
  name = str(path.relative_to(stage))
  if path.is_symlink():
   target = path.resolve()
   assert target.is_relative_to(stage)
   dependency_links[name] = os.readlink(path)
   pending.append(target)
   if target.parent.name == 'node_modules' or target.parent.parent.name == 'node_modules':
    modules = target.parent if target.parent.name == 'node_modules' else target.parent.parent
    if modules.is_relative_to(stage/'.pnpm'):pending.extend(modules.iterdir())
  elif path.is_dir():pending.extend(p for p in path.iterdir() if p.name != '.bin')
  else:z.write(path,name)
 z.writestr('links.json',json.dumps(dependency_links))
