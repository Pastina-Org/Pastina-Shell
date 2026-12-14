package local.marinara.standalone;

import java.io.*;
import java.net.*;
import org.json.*;

final class CallsStatus {
    static String read(String origin,String token)throws Exception{
        if(origin==null||!origin.matches("http://127[.]0[.]0[.]1:[0-9]+")||token==null)
            return "Start Marinara to check Calls.";
        HttpURLConnection c=(HttpURLConnection)new URL(origin+"/api/capability-packages/installed").openConnection(Proxy.NO_PROXY);
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(5000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Cookie","MarinaraAndroidSession="+token);
        c.setRequestProperty("Origin",origin);
        try{
            int code=c.getResponseCode();
            if(code!=200)return "Could not read the installed package list (HTTP "+code+").";
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] b=new byte[32768];int n;
                while((n=in.read(b))!=-1){
                    if(out.size()+n>16777216)throw new IOException("Registry too large");
                    out.write(b,0,n);
                }
                return describe(new JSONArray(out.toString("UTF-8")));
            }
        }finally{c.disconnect();}
    }
    static String describe(JSONArray packages)throws Exception{
        StringBuilder report=new StringBuilder();
        for(int i=0;i<packages.length();i++){
            JSONObject item=packages.getJSONObject(i),manifest=item.getJSONObject("manifest");
            JSONArray kinds=manifest.getJSONArray("kind");
            boolean calls=false;
            for(int k=0;k<kinds.length();k++)if("conversation-calls".equals(kinds.optString(k)))calls=true;
            if(!calls)continue;
            String status=item.optString("status","unknown"),ready=item.optString("readiness","unknown");
            JSONObject entry=manifest.optJSONObject("entrypoints");
            boolean client=entry!=null&&!entry.isNull("client")&&!entry.optString("client").isEmpty();
            report.append(item.optString("id")).append("  ").append(item.optString("version")).append("\nStatus: ").append(status)
                .append("\nReadiness: ").append(ready).append("\nClient component declared: ").append(client?"yes":"no").append("\n\n");
            if("error".equals(status)||"error".equals(ready)){
                report.append("Package error. Check Logs → Live server log.");
                for(String key:new String[]{"error","readinessError"})if(!item.isNull(key)){
                    String message=item.optString(key);
                    report.append("\n").append(message.substring(0,Math.min(500,message.length())));
                }
            }else if("restart-required".equals(status))report.append("Marinara still reports a pending restart. If you already restarted the server, check the live server log for package errors.");
            else if(!client)report.append("The package does not declare the client component needed for the Calls settings.");
            else if("active".equals(status))report.append("Open a finished Conversation chat → Chat Settings → Agents → Calls. Audio/Video Calls shows the call button. Call Audio Pipeline enables calls. This check cannot confirm that the client component rendered.");
            else report.append("Marinara has not marked this package active.");
            report.append("\n\n");
        }
        return report.length()>0?report.toString():"The running server lists no installed Calls package. Check Agents → Agent Organizer → Conversation. A rebuild is not required for a normal package install.";
    }
}
