import subprocess as sp,hashlib,concurrent.futures,pathlib,json
pk=json.load(open('project/runtime.json'))
def fetch(k):
 f,h=pk[k]
 dest=k+'.deb'
 if not pathlib.Path(dest).exists():
  sp.run(['curl','--retry','3','-fsSL','https://packages.termux.dev/apt/termux-main/'+f,'-o',dest],check=True)
 if hashlib.sha256(open(dest,'rb').read()).hexdigest()!=h:raise ValueError(k)
 sp.run(['dpkg-deb','-x',dest,'root'],check=True)
with concurrent.futures.ThreadPoolExecutor(6) as pool:list(pool.map(fetch,pk))
