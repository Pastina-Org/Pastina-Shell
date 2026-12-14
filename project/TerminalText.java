package local.marinara.standalone;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TerminalText {
    private static final Pattern ESCAPE=Pattern.compile("\\x1b(?:\\[([0-9;]*)([ -/]*)([@-~])|\\][^\\x07\\x1b]*(?:\\x07|\\x1b\\\\)|[ -/]*[@-Z\\\\-_])");
    private static final int[] PALETTE={
        0xff84909c,0xffed7a83,0xff8dce9c,0xffeed28b,0xff83acfa,0xffcf9ef1,0xff80d0d6,0xffd9e1e9,
        0xff9da7b1,0xffffa0a6,0xffa9e9b6,0xffffe2a3,0xffa4c1ff,0xffdeb7ff,0xffa4e9ec,0xfff6f8fa
    };
    private static final int DEFAULT=0xffd9e1e9;
    static String plain(CharSequence text){return ESCAPE.matcher(text).replaceAll("").replace("\r\n","\n").replace('\r','\n');}
    static CharSequence colors(String text){
        SpannableStringBuilder out=new SpannableStringBuilder();
        Matcher cursor=ESCAPE.matcher(text);
        int last=0,color=DEFAULT;
        boolean bold=false;
        while(cursor.find()){
            append(out,text.substring(last,cursor.start()),color,bold);
            last=cursor.end();
            if(!"m".equals(cursor.group(3))||!cursor.group(2).isEmpty())continue;
            String[] codes=cursor.group(1).split(";",-1);
            for(int i=0;i<codes.length;i++){
                try{
                    int code=codes[i].isEmpty()?0:Integer.parseInt(codes[i]);
                    if(code==0){color=DEFAULT;bold=false;}
                    else if(code==1)bold=true;
                    else if(code==22)bold=false;
                    else if(code==39)color=DEFAULT;
                    else if(code>=30&&code<=37)color=PALETTE[code-30];
                    else if(code>=90&&code<=97)color=PALETTE[code-82];
                    else if(code==38&&i+2<codes.length&&codes[i+1].equals("5")){color=indexed(Integer.parseInt(codes[i+2]));i+=2;}
                    else if(code==38&&i+4<codes.length&&codes[i+1].equals("2")){color=android.graphics.Color.rgb(channel(codes[i+2]),channel(codes[i+3]),channel(codes[i+4]));i+=4;}
                }catch(NumberFormatException ignored){}
            }
        }
        append(out,text.substring(last),color,bold);
        return out;
    }
    private static void append(SpannableStringBuilder out,String part,int color,boolean bold){
        if(part.isEmpty())return;
        int from=out.length();
        out.append(part.replace("\r\n","\n").replace('\r','\n'));
        if(bold)out.setSpan(new StyleSpan(Typeface.BOLD),from,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if(color!=DEFAULT)out.setSpan(new ForegroundColorSpan(color),from,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    private static int channel(String s){return Math.max(0,Math.min(255,Integer.parseInt(s)));}
    private static int indexed(int n){
        if(n<0||n>255)return DEFAULT;
        if(n<16)return PALETTE[n];
        if(n>=232){int v=8+(n-232)*10;return android.graphics.Color.rgb(v,v,v);}
        int[] levels={0,95,135,175,215,255};
        n-=16;
        return android.graphics.Color.rgb(levels[n/36],levels[(n/6)%6],levels[n%6]);
    }
}
