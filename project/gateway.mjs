import {spawn} from 'node:child_process';
import {sanitizeWorkspaceShellEnv,spawnWorkspaceSandboxedShell as restricted} from './engine/packages/server/dist/services/professor-mari/workspace-shell-sandbox.js';
export * from './engine/packages/server/dist/services/professor-mari/workspace-shell-sandbox.js';
export async function spawnWorkspaceSandboxedShell(input){
 const control=globalThis[Symbol.for('local.marinara.control')];
 if(input.codeCheck)return restricted(input);
 if(!control?.enabled){
  console.warn('[Pastina] Mari Bash command denied by session switch');
  if(!control)throw new Error("Pastina Shell Bash controls are unavailable. No command ran.");
  throw new Error(control.warning+" "+control.alternative+"\n\n"+control.off);
 }
 const env=sanitizeWorkspaceShellEnv(input.env);
 for(const name of ['HOME','PATH','LD_LIBRARY_PATH','TMPDIR','SHELL','NODE_EXTRA_CA_CERTS']){
  if(process.env[name])env[name]=process.env[name];
 }
 const child=spawn(process.env.SHELL,['--noprofile','--norc','-c',input.command],{cwd:input.workspaceRoot,env,detached:true});
 control.children.add(child);
 child.once('close',()=>control.children.delete(child));
 child.stdin?.end();
 return {child,backend:'Android app access including files and network. Desktop restrictions do not apply',cleanup:async()=>{}};
}
