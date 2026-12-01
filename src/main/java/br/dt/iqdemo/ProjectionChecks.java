package br.dt.iqdemo;
import java.nio.ByteBuffer;
import java.util.*;

// Pure validation and bounded RGBA sampling. No storage, network or input actions.
final class ProjectionChecks {
    static final int APP_SOURCE=8, MAX_PIXELS=12000000;
    static final long TECHNICAL_LIMIT_MS=4000L;
    enum OutputStep { BLOCKED, CONNECT_TECHNICAL, WAIT_TECHNICAL, READY, TIMEOUT, SIZE_MISMATCH }
    // No surface, including the technical sink, is allowed in a blocked context.
    static OutputStep outputStep(boolean contextOk,boolean resized,boolean visible,boolean sizeMatches,boolean technicalAttached,long elapsed){
        if(!contextOk)return OutputStep.BLOCKED;
        if(technicalAttached&&elapsed>=TECHNICAL_LIMIT_MS)return OutputStep.TIMEOUT;
        if(resized&&visible)return sizeMatches?OutputStep.READY:OutputStep.SIZE_MISMATCH;
        if(!technicalAttached)return OutputStep.CONNECT_TECHNICAL;
        return OutputStep.WAIT_TECHNICAL;
    }
    static long sessionLimitForIndex(int index){return index==0?15000L:index==1?45000L:index==2?180000L:0L;}
    static boolean validSessionLimit(long ms){return ms==15000L||ms==45000L||ms==180000L;}
    static boolean appOnly(int api,int sources){return api>=37&&sources==APP_SOURCE;}
    static boolean dimensions(int w,int h){return w>=96&&h>=80&&w<=5000&&h<=5000&&(long)w*h<=MAX_PIXELS;}
    static boolean match(int w,int h,int windowW,int windowH){return dimensions(w,h)&&w==windowW&&h==windowH;}
    static boolean oneMarket(Set<String> assets,Set<String> modes,String asset,String mode){
        return assets.size()==1&&assets.contains(asset)&&modes.size()==1&&modes.contains(mode);
    }
    static boolean navigationContainer(String id,String parent,String cls,int children,boolean safeChildren){
        return "left_panel_deposit".equals(id)&&"leftPanelList".equals(parent)&&
            ("android.widget.LinearLayout".equals(cls)||"android.widget.FrameLayout".equals(cls)||"android.widget.RelativeLayout".equals(cls))
            &&children==1&&safeChildren;
    }
    static final class Sample {
        final int width,height;final int[] pixels;final boolean dark;
        final byte[] pooledColors;
        Sample(int w,int h,int[] p,boolean dark,byte[] pooled){width=w;height=h;pixels=p;this.dark=dark;pooledColors=pooled;}
    }
    static Sample sample(ByteBuffer b,int width,int height,int rowStride,int pixelStride,int l,int t,int r,int bottom){
        if(!dimensions(width,height)||pixelStride!=4||rowStride<width*4||(long)rowStride*(height-1)+4L*width>b.remaining()||
            !ChartPixels.validCrop(l,t,r,bottom))throw new IllegalArgumentException("BUFFER_OU_REGIAO_INVALIDOS");
        int x0=width*l/100,y0=height*t/100,cw=width*r/100-x0,ch=height*bottom/100-y0;
        double scale=Math.min(1,Math.min((double)ChartPixels.MAX_W/cw,(double)ChartPixels.MAX_H/ch));
        int w=(int)(cw*scale),h=(int)(ch*scale);
        if(w<96||h<80)throw new IllegalArgumentException("REGIAO_PEQUENA");
        int[] pixels=new int[w*h];int dark=0,offset=b.position();
        // Preserve the original nearest-neighbour sample for the existing recognizer.
        // A separate bounded colour mask retains thin traces inside the SAME authorized crop.
        byte[] pooled=(cw>w||ch>h)&&(long)cw*ch<=4000000L?new byte[w*h]:null;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int k=offset+(y0+y*ch/h)*rowStride+(x0+x*cw/w)*4;
            int rr=b.get(k)&255,g=b.get(k+1)&255,bb=b.get(k+2)&255,a=b.get(k+3)&255;
            pixels[y*w+x]=(a<<24)|(rr<<16)|(g<<8)|bb;
            if(a<16||(rr<=4&&g<=4&&bb<=4))dark++;
            if(pooled!=null){
                int flags=0;
                for(int sy=y*ch/h;sy<(y+1)*ch/h;sy++){
                    int row=offset+(y0+sy)*rowStride;
                    for(int sx=x*cw/w;sx<(x+1)*cw/w;sx++){
                        int i=row+(x0+sx)*4;
                        int argb=((b.get(i+3)&255)<<24)|((b.get(i)&255)<<16)|((b.get(i+1)&255)<<8)|(b.get(i+2)&255);
                        flags|=ChartPixels.color(argb);
                    }
                }
                pooled[y*w+x]=(byte)flags; // 3 means mixed colours, not a usable trace.
            }
        }
        return new Sample(w,h,pixels,dark*200L>=pixels.length*199L,pooled);
    }
}
