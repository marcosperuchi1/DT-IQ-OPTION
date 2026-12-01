package br.dt.iqdemo;
import java.util.*;
public final class WickRefinementTest {
    static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("Wick "+n);}
    public static void main(String[] args){
        int w=120,h=100;
        ChartPixels.Body b=new ChartPixels.Body(2,48,52,38,60,40,55);
        ChartPixels.Result base=new ChartPixels.Result(w,h,1,0,1,true,"TEST",Collections.singletonList(b));
        byte[] mask=new byte[w*h];
        for(int y=30;y<=65;y++)mask[y*w+50]=2;
        WickRefinement.Result r=WickRefinement.refine(base,mask);
        ok(r.top[0]==30&&r.bottom[0]==65&&r.extended==1&&r.valid[0]);
        ok(b.top==38&&b.bottom==60&&b.bodyTop==40&&b.bodyBottom==55);
        mask[35*w+50]=0;r=WickRefinement.refine(base,mask);ok(r.top[0]==36&&r.bottom[0]==65);
        mask[39*w+49]=3;r=WickRefinement.refine(base,mask);ok(r.top[0]==38&&r.bottom[0]==65);
        Arrays.fill(mask,(byte)0);
        for(int y=0;y<=65;y++)mask[y*w+50]=2;
        r=WickRefinement.refine(base,mask);ok(r.top[0]==38&&r.bottom[0]==65);
        Arrays.fill(mask,(byte)0);
        for(int y=30;y<=65;y++)mask[y*w+45]=2;
        r=WickRefinement.refine(base,mask);ok(r.extended==0&&!r.valid[0]);
        ok(WickRefinement.refine(base,null)==null);
        ok(WickRefinement.refine(base,new byte[1])==null);
        System.out.println(n+" wick checks passed");
    }
}
