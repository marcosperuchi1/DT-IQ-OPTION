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
        // Reproduce measured contrasts and matching scores of the real report.
        List<ScaleStripPixels.Candidate> observed=Arrays.asList(
            new ScaleStripPixels.Candidate("1M",94,106,125),
            new ScaleStripPixels.Candidate("18H",138,40,220),
            new ScaleStripPixels.Candidate("3H",87,32,124),
            new ScaleStripPixels.Candidate("1H",110,112,125),
            new ScaleStripPixels.Candidate("30m",119,87,130),
            new ScaleStripPixels.Candidate("15m",114,35,132),
            new ScaleStripPixels.Candidate("5m",144,47,126));
        String state="ROTULOS_VISUAIS_CANDIDATOS";
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,observed)).equals("18H"));
        ArrayList<ScaleStripPixels.Candidate> ambiguous=new ArrayList<>(observed);
        ambiguous.set(3,new ScaleStripPixels.Candidate("1H",110,112,215));
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,ambiguous)).isEmpty());
        ambiguous.set(3,new ScaleStripPixels.Candidate("INDEFINIDO",110,10,125));
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,ambiguous)).isEmpty());
        ambiguous=new ArrayList<>(observed);Collections.reverse(ambiguous);
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,ambiguous)).isEmpty());
        ok(ScaleStripProjection.authorized("com.iqoption",45000L,new int[]{31,93,83,100}));
        ok(!ScaleStripProjection.authorized("com.iqoption.twa",45000L,new int[]{31,93,83,100}));
        ok(!ScaleStripProjection.authorized("com.iqoption",180000L,new int[]{31,93,83,100}));
        ok(!ScaleStripProjection.authorized("com.iqoption",45000L,new int[]{30,93,83,100}));
        ok(!ScaleStripProjection.authorized("com.iqoption",45000L,new int[]{31,93,84,100}));
        int[] selector={576,1005,738,1080},clock={2020,1005,2400,1080};
        ok(ScaleStripProjection.anchors(2400,1080,selector,clock));
        ok(!ScaleStripProjection.anchors(2400,1080,new int[]{576,1005,760,1080},clock));
        ok(!ScaleStripProjection.anchors(2400,1080,selector,new int[]{1980,1005,2400,1080}));
        ok(!ScaleStripProjection.anchors(2400,1080,selector,null));
        ok(!ScaleStripProjection.anchors(1080,2400,selector,clock));
        int sw=1000,sh=400,stride=sw*4+12;
        java.nio.ByteBuffer buffer=java.nio.ByteBuffer.allocate(stride*sh+7);
        buffer.position(7);
        for(int y=0;y<sh;y++)for(int x=0;x<sw;x++){
            int k=7+y*stride+x*4;boolean inside=x>=310&&x<830&&y>=372;
            buffer.put(k,(byte)(inside?31:255));buffer.put(k+1,(byte)(inside?32:0));buffer.put(k+2,(byte)(inside?33:0));buffer.put(k+3,(byte)255);
        }
        ProjectionChecks.Sample sample=ScaleStripProjection.sample(buffer,sw,sh,stride,4);
        ok(sample.width==520&&sample.height==28&&sample.pooledColors==null&&!sample.dark&&buffer.position()==7);
        for(int pixel:sample.pixels)if(pixel!=0xff1f2021)throw new AssertionError("Outside authorized scale crop");
        ok(!ChartPixels.validCrop(31,93,83,100));
        // Synthetic 10H and 12H glyphs. The actual Android font and
        // device pixels still need independent on-device validation.
        String[] zero={"111","101","101","101","111"};
        float[] ten=new float[13*5],twelve=new float[13*5];
        for(int y=0;y<5;y++){
            for(int x=0;x<3;x++){
                ten[y*13+x]=twelve[y*13+x]=ONE[y].charAt(x)=='1'?255:0;
                ten[y*13+x+4]=zero[y].charAt(x)=='1'?255:0;
                twelve[y*13+x+4]=TWO[y].charAt(x)=='1'?255:0;
            }
            for(int x=0;x<5;x++)ten[y*13+x+8]=twelve[y*13+x+8]=H[y].charAt(x)=='1'?255:0;
        }
        ScaleStripPixels.Shape tenShape=ScaleStripPixels.shape(ten,13,5),twelveShape=ScaleStripPixels.shape(twelve,13,5);
        List<ScaleStripPixels.Template> extended=new ArrayList<>(refs);
        extended.add(new ScaleStripPixels.Template("10H",tenShape));
        extended.add(new ScaleStripPixels.Template("12H",twelveShape));
        ok(ScaleStripPixels.compare(tenShape,extended,220).label.equals("10H"));
        ok(ScaleStripPixels.compare(twelveShape,extended,220).label.equals("12H"));
        ok(ScaleStripPixels.compare(a,extended,115).label.equals("1H"));
        ok(ScaleStripPixels.compare(tenShape,Arrays.asList(new ScaleStripPixels.Template("10H",tenShape),new ScaleStripPixels.Template("12H",tenShape)),220).label.equals("INDEFINIDO"));
        List<String> vocabulary=Arrays.asList(ScaleStripPixels.LABELS);
        ok(vocabulary.indexOf("12H")<vocabulary.indexOf("10H")&&vocabulary.indexOf("10H")<vocabulary.indexOf("8H"));
        List<ScaleStripPixels.Candidate> tenStrip=Arrays.asList(
            new ScaleStripPixels.Candidate("1M",90,112,115),
            new ScaleStripPixels.Candidate("1D",141,80,115),
            new ScaleStripPixels.Candidate("10H",100,50,220),
            new ScaleStripPixels.Candidate("1H",111,114,115),
            new ScaleStripPixels.Candidate("30m",113,91,115),
            new ScaleStripPixels.Candidate("15m",116,35,115),
            new ScaleStripPixels.Candidate("5m",147,48,115));
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,tenStrip)).equals("10H"));
        ArrayList<ScaleStripPixels.Candidate> oldUncertain=new ArrayList<>(tenStrip);
        oldUncertain.set(2,new ScaleStripPixels.Candidate("INDEFINIDO",135,2,220));
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,oldUncertain)).isEmpty());
        // 5H is a separate label from 5m and from the previously added 10H.
        // Synthetic shapes only: measured device glyph scores must be validated separately.
        String[] five={"111","100","111","001","111"};
        String[] lowerM={"00000","11010","10101","10101","10101"};
        ScaleStripPixels.Shape fiveHours=ScaleStripPixels.shape(glyph(five,H),9,5);
        ScaleStripPixels.Shape fiveMinutes=ScaleStripPixels.shape(glyph(five,lowerM),9,5);
        extended.add(new ScaleStripPixels.Template("5H",fiveHours));
        extended.add(new ScaleStripPixels.Template("5m",fiveMinutes));
        ok(ScaleStripPixels.compare(fiveHours,extended,220).label.equals("5H"));
        ok(ScaleStripPixels.compare(fiveMinutes,extended,115).label.equals("5m"));
        ok(ScaleStripPixels.compare(tenShape,extended,220).label.equals("10H"));
        ok(ScaleStripPixels.compare(a,extended,115).label.equals("1H"));
        ok(vocabulary.indexOf("6H")<vocabulary.indexOf("5H")&&vocabulary.indexOf("5H")<vocabulary.indexOf("4H"));
        ArrayList<ScaleStripPixels.Candidate> fiveStrip=new ArrayList<>(tenStrip);
        fiveStrip.set(2,new ScaleStripPixels.Candidate("5H",100,50,220));
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,fiveStrip)).equals("5H"));
        fiveStrip.set(2,new ScaleStripPixels.Candidate("5H",135,2,220));
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,fiveStrip)).isEmpty());
        // 20H is new observed vocabulary, not a guessed intermediate label.
        float[] twenty=new float[13*5];
        for(int y=0;y<5;y++){
            for(int x=0;x<3;x++){
                twenty[y*13+x]=TWO[y].charAt(x)=='1'?255:0;
                twenty[y*13+x+4]=zero[y].charAt(x)=='1'?255:0;
            }
            for(int x=0;x<5;x++)twenty[y*13+x+8]=H[y].charAt(x)=='1'?255:0;
        }
        ScaleStripPixels.Shape twentyShape=ScaleStripPixels.shape(twenty,13,5);
        extended.add(new ScaleStripPixels.Template("20H",twentyShape));
        ok(ScaleStripPixels.compare(twentyShape,extended,220).label.equals("20H"));
        ok(ScaleStripPixels.compare(tenShape,extended,220).label.equals("10H"));
        ok(ScaleStripPixels.compare(fiveHours,extended,220).label.equals("5H"));
        ok(vocabulary.indexOf("1D")<vocabulary.indexOf("20H")&&vocabulary.indexOf("20H")<vocabulary.indexOf("18H"));
        ArrayList<ScaleStripPixels.Candidate> twentyStrip=new ArrayList<>(tenStrip);
        twentyStrip.set(2,new ScaleStripPixels.Candidate("20H",100,50,220));
        ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,twentyStrip)).equals("20H"));
        // User-observed 3H, 4H and 5H are all present. Check separate
        // digit/suffix shapes; these synthetic glyphs are not device samples.
        String[] threeDigits={"111","001","111","001","111"};
        String[] fourDigits={"101","101","111","001","001"};
        ScaleStripPixels.Shape threeH=ScaleStripPixels.shape(glyph(threeDigits,H),9,5);
        ScaleStripPixels.Shape fourH=ScaleStripPixels.shape(glyph(fourDigits,H),9,5);
        ok(threeH.parts!=null&&fourH.parts!=null&&fiveHours.parts!=null);
        List<ScaleStripPixels.Template> focus=Arrays.asList(new ScaleStripPixels.Template("3H",threeH),
            new ScaleStripPixels.Template("4H",fourH),new ScaleStripPixels.Template("5H",fiveHours));
        ok(ScaleStripPixels.compare(threeH,focus,220).label.equals("3H"));
        ok(ScaleStripPixels.compare(fourH,focus,220).label.equals("4H"));
        ok(ScaleStripPixels.compare(fiveHours,focus,220).label.equals("5H"));
        // Deliberately controlled whole-label ambiguity: the synthetic
        // whole maps differ by .012 while separate parts remain distinct.
        float[] uniform=new float[ScaleStripPixels.NW*ScaleStripPixels.NH];
        float[] nearMap=uniform.clone(),farMap=uniform.clone();
        Arrays.fill(nearMap,.012f);Arrays.fill(farMap,.15f);
        ScaleStripPixels.Shape ambiguousQuery=new ScaleStripPixels.Shape(uniform,1.8,threeH.parts);
        List<ScaleStripPixels.Template> focusAmbiguous=Arrays.asList(
            new ScaleStripPixels.Template("3H",new ScaleStripPixels.Shape(uniform,1.8,threeH.parts)),
            new ScaleStripPixels.Template("5H",new ScaleStripPixels.Shape(nearMap,1.8,fiveHours.parts)),
            new ScaleStripPixels.Template("4H",new ScaleStripPixels.Shape(farMap,1.8,fourH.parts)));
        ScaleStripPixels.Candidate resolved=ScaleStripPixels.compare(ambiguousQuery,focusAmbiguous,220);
        ok(resolved.label.equals("3H")&&resolved.refined&&resolved.wholeMargin==12&&resolved.partMargin>=75);
        ok(resolved.wholeBest.equals("3H")&&resolved.wholeSecond.equals("5H")&&resolved.partBest.equals("3H"));
        ok(resolved.withBounds(5,5,23,15).refined&&resolved.withBounds(5,5,23,15).wholeMargin==12);
        ScaleStripPixels.Shape disagreement=new ScaleStripPixels.Shape(uniform,1.8,fiveHours.parts);
        ok(ScaleStripPixels.compare(disagreement,focusAmbiguous,220).label.equals("INDEFINIDO"));
        ok(ScaleStripPixels.compare(new ScaleStripPixels.Shape(uniform,1.8),focusAmbiguous,220).label.equals("INDEFINIDO"));
        List<ScaleStripPixels.Template> incomplete=new ArrayList<>(focusAmbiguous);
        incomplete.add(new ScaleStripPixels.Template("10H",new ScaleStripPixels.Shape(nearMap,1.8)));
        ok(ScaleStripPixels.compare(ambiguousQuery,incomplete,220).label.equals("INDEFINIDO"));
        // Preserve the exact competing names for the next real report.
        ScaleStripPixels.Candidate unresolved=ScaleStripPixels.compare(disagreement,focusAmbiguous,220);
        ok(unresolved.wholeBest.equals("3H")&&unresolved.wholeSecond.equals("5H")&&unresolved.partBest.equals("5H"));
        for(String hour:new String[]{"3H","4H","5H"}){
            ArrayList<ScaleStripPixels.Candidate> recognizedHours=new ArrayList<>(tenStrip);
            recognizedHours.set(2,new ScaleStripPixels.Candidate(hour,100,50,220));
            ok(ScaleStripPixels.highlightCandidate(new ScaleStripPixels.Result(state,recognizedHours)).equals(hour));
        }
        // No selected-scale confirmation or action even when contrast differs.
        System.out.println(checks+" local scale-strip checks passed");
    }
}
