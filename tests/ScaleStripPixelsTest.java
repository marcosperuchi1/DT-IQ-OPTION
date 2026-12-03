package br.dt.iqdemo;
import java.util.*;
final class ScaleStripPixelsTest {
    static int checks;
    static void ok(boolean b){if(!b)throw new AssertionError("check "+(checks+1));checks++;}
    static final String[] H={"10001","10001","11111","10001","10001"};
    static final String[] D={"11110","10001","10001","10001","11110"};
    static final String[] ONE={"010","110","010","010","111"};
    static final String[] TWO={"111","001","111","100","111"};
    static float[] glyph(String[] a,String[] b){
        float[] out=new float[9*5];
        for(int y=0;y<5;y++){
            for(int x=0;x<3;x++)if(a[y].charAt(x)=='1')out[y*9+x]=255;
            for(int x=0;x<5;x++)if(b[y].charAt(x)=='1')out[y*9+x+4]=255;
        }
        return out;
    }
    public static void main(String[] args){
        ok(ScaleStripPixels.cropSize(585,46));
        ok(!ScaleStripPixels.cropSize(1068,448));
        ok(!ScaleStripPixels.cropSize(4097,46));
        ok(!ScaleStripPixels.cropSize(585,10));
        float[] one=glyph(ONE,H),two=glyph(TWO,H),day=glyph(ONE,D);
        ScaleStripPixels.Shape a=ScaleStripPixels.shape(one,9,5),b=ScaleStripPixels.shape(two,9,5),c=ScaleStripPixels.shape(day,9,5);
        ok(a!=null&&b!=null&&c!=null);
        List<ScaleStripPixels.Template> refs=Arrays.asList(new ScaleStripPixels.Template("1H",a),new ScaleStripPixels.Template("2H",b),new ScaleStripPixels.Template("1D",c));
        ok(ScaleStripPixels.compare(a,refs,90).label.equals("1H"));
        ok(ScaleStripPixels.compare(b,refs,90).label.equals("2H"));
        ok(ScaleStripPixels.compare(c,refs,90).label.equals("1D"));
        ok(ScaleStripPixels.compare(a,Arrays.asList(new ScaleStripPixels.Template("1H",a),new ScaleStripPixels.Template("1D",a)),90).label.equals("INDEFINIDO"));
        ok(ScaleStripPixels.compare(a,Collections.singletonList(new ScaleStripPixels.Template("1H",a)),90).label.equals("INDEFINIDO"));
        int[] pixels=new int[360*40];Arrays.fill(pixels,0xff182030);
        ok(ScaleStripPixels.analyze(pixels,360,40,refs).candidates.isEmpty());
        // Repeated glyphs on a dark, isolated, synthetic strip.
        float[][] shapes={one,two,day};
        for(int i=0;i<3;i++)for(int y=0;y<5;y++)for(int x=0;x<9;x++)if(shapes[i][y*9+x]>0)
            for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++)pixels[(14+2*y+dy)*360+40+100*i+2*x+dx]=0xffbababa;
        ScaleStripPixels.Result r=ScaleStripPixels.analyze(pixels,360,40,refs);
        ok(r.state.equals("ROTULOS_VISUAIS_CANDIDATOS")&&r.candidates.size()==3);
        // No selected-scale inference even when contrast differs.
        System.out.println(checks+" local scale-strip checks passed");
    }
}
