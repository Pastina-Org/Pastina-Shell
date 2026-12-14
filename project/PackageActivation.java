package local.marinara.standalone;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

final class PackageActivation {
    static String read(String origin,String token,File log)throws Exception{
        if(origin==null||!origin.matches("http://127[.]0[.]0[.]1:[0-9]+")||token==null)
            return "Start Marinara to check package activation.";
        HttpURLConnection conn=(HttpURLConnection)new URL(origin+"/api/admin/runtime-diagnostics").openConnection(Proxy.NO_PROXY);
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Cookie","MarinaraAndroidSession="+token);
        conn.setRequestProperty("Origin",origin);
        StringBuilder report=new StringBuilder();
        try{
            int status=conn.getResponseCode();
            if(status==200){
                try(InputStream in=conn.getInputStream()){
                    ByteArrayOutputStream response=new ByteArrayOutputStream();
                    byte[] buffer=new byte[16384];int n;
                    while((n=in.read(buffer))!=-1){
                        if(response.size()+n>4194304)throw new IOException();
                        response.write(buffer,0,n);
                    }
                    JSONObject root=new JSONObject(response.toString("UTF-8")).getJSONObject("capabilityPackages");
                    JSONArray packages=root.getJSONArray("packages");
                    if(packages.length()==0)report.append("No packages installed.\n");
                    for(int i=0;i<packages.length();i++){
                        JSONObject item=packages.getJSONObject(i);
                        report.append(item.optString("id")).append(" ").append(item.optString("version")).append("\n")
                            .append(item.optString("state")).append(" · ").append(item.optString("readiness")).append("\n");
                        if(!item.isNull("error"))report.append(item.optString("error")).append("\n");
                        if(!item.isNull("lastActivationFailureAt"))
                            report.append("Last activation failure ").append(item.optString("lastActivationFailureAt")).append("\n");
                        report.append("\n");
                    }
                }
            }else report.append("Runtime diagnostics HTTP ").append(status).append("\n");
        }finally{conn.disconnect();}
        ArrayDeque<String> messages=new ArrayDeque<>();
        if(log.isFile())try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(log),StandardCharsets.UTF_8))){
            String line;
            while((line=in.readLine())!=null){
                String lower=line.toLowerCase(Locale.ROOT);
                if(!lower.contains("capability package")&&!lower.contains("package runtime dependenc")&&!lower.contains("conversation-calls"))continue;
                if(messages.size()==24)messages.removeFirst();
                messages.addLast(line.substring(0,Math.min(1800,line.length())));
            }
        }
        if(!messages.isEmpty()){
            report.append("\nPackage entries from the live server log\n");
            for(String line:messages)report.append(line).append("\n");
        }
        return report.toString();
    }
}
