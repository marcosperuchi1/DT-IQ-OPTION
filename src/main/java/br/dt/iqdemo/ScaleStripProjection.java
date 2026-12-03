package br.dt.iqdemo;

import java.nio.ByteBuffer;

// Separate, explicitly authorized, read-only bottom strip experiment.
// The preexisting chart crop and its privacy gate are unchanged.
final class ScaleStripProjection {
    static final int L=31,T=93,R=83,B=100;
    static final long LIMIT_MS=45000L;
    static boolean exactCrop(int l,int t,int r,int b){
        return l==L&&t==T&&r==R&&b==B;
    }
    static boolean authorized(String pkg,long limit,int[] crop){
        return ChartNavigation.PACKAGE.equals(pkg)&&limit==LIMIT_MS&&crop!=null&&crop.length==4&&exactCrop(crop[0],crop[1],crop[2],crop[3]);
    }
    private static boolean bottomAnchor(int w,int h,int[] box){
        return box!=null&&box.length==4&&box[0]>=0&&box[1]>=0&&box[2]<=w&&box[3]<=h&&
            box[2]>box[0]&&box[3]>box[1]&&box[1]*100L>=90L*h&&box[1]*100L<=97L*h&&box[3]*100L>=98L*h;
    }
    static boolean anchors(int w,int h,int[] selector,int[] clock){
        if(!ProjectionChecks.dimensions(w,h)||w<=h||
            !ScaleStripPixels.cropSize(w*R/100-w*L/100,h*B/100-h*T/100)||
            !bottomAnchor(w,h,selector)||!bottomAnchor(w,h,clock))return false;
        return selector[0]*100L>=18L*w&&selector[2]<=w*L/100&&
            selector[2]*100L>=27L*w&&clock[0]>=w*R/100&&clock[0]*100L>=83L*w&&
            clock[2]*100L>=96L*w&&Math.abs((long)selector[1]-clock[1])*100<=3L*h;
    }
    static ProjectionChecks.Sample sample(ByteBuffer b,int width,int height,int rowStride,int pixelStride){
        if(!ProjectionChecks.dimensions(width,height)||width<=height||pixelStride!=4||
            rowStride<width*4||(long)rowStride*(height-1)+4L*width>b.remaining())
            throw new IllegalArgumentException("BUFFER_ESCALA_INVALIDO");
        int x0=width*L/100,y0=height*T/100,w=width*R/100-x0,h=height*B/100-y0;
        if(!ScaleStripPixels.cropSize(w,h))throw new IllegalArgumentException("FAIXA_ESCALA_INCOMPATIVEL");
        int[] pixels=new int[w*h];int dark=0,offset=b.position();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int k=offset+(y0+y)*rowStride+(x0+x)*4;
            int rr=b.get(k)&255,g=b.get(k+1)&255,bb=b.get(k+2)&255,a=b.get(k+3)&255;
            pixels[y*w+x]=(a<<24)|(rr<<16)|(g<<8)|bb;
            if(a<16||(rr<=4&&g<=4&&bb<=4))dark++;
        }
        return new ProjectionChecks.Sample(w,h,pixels,dark*200L>=pixels.length*199L,null);
    }
}
