package br.dt.iqdemo;
import java.util.*;
public final class ChartCalibrationTest{
    static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("Calibration check "+n);}
    static void near(double a,double b,double tolerance){ok(Math.abs(a-b)<=tolerance);}
    static void bad(Runnable r){n++;try{r.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        double[] x={5,15,25,45,55,65,75,105,115,125,135,145};
        ChartCalibration.Grid g=ChartCalibration.fit(x);ok(g.valid);near(g.step,10,1e-8);ok(Arrays.equals(g.missing,new int[]{3,8,9}));ok(g.slots[11]==14);
        double[] noisy=x.clone();for(int i=0;i<noisy.length;i++)noisy[i]+=(i%2==0?.4:-.4);
        ok(ChartCalibration.fit(noisy).valid);
        ok(!ChartCalibration.fit(new double[]{1,2,3}).valid);
        ok(!ChartCalibration.fit(new double[]{1,11,21,31,31,51,61,71}).valid);
        ok(!ChartCalibration.fit(new double[]{1,11,21,37,47,57,67,77}).valid);
        ok(!ChartCalibration.fit(new double[]{1,11,21,31,41,51,61,200}).valid);
        ok(!ChartCalibration.fit(new double[]{1,11,21,31,41,51,61,Double.NaN}).valid);
        ChartCalibration.PriceScale p=new ChartCalibration.PriceScale(100,300,1.20,1.10,2);
        near(p.price(200),1.15,1e-8);near(p.perPixel,.0005,1e-10);near(p.minimumUncertainty,.002,1e-10);
        ChartPixels.Body green=new ChartPixels.Body(2,5,8,15,70,30,50);
        double[] q=ChartCalibration.estimate(green,p,100,200,100);
        near(q[0],1.15,1e-8);near(q[1],1.185,1e-8);near(q[2],1.13,1e-8);near(q[3],1.17,1e-8);
        ChartPixels.Body red=new ChartPixels.Body(1,5,8,15,70,30,50);
        double[] z=ChartCalibration.estimate(red,p,100,200,100);
        near(z[0],q[3],1e-8);near(z[3],q[0],1e-8);
        bad(()->new ChartCalibration.PriceScale(100,110,1.2,1.1,1));
        bad(()->new ChartCalibration.PriceScale(100,300,1.1,1.2,1));
        bad(()->new ChartCalibration.PriceScale(100,300,Double.NaN,1.1,1));
        bad(()->p.price(99));bad(()->p.price(301));
        ChartCalibration.TimeScale t=new ChartCalibration.TimeScale(g,10,310,1800,60,640,640);
        near(t.secondsPerSlot,60,1e-8);ok(t.compatible);
        ok(!new ChartCalibration.TimeScale(g,10,310,1800,30,640,640).compatible);
        bad(()->new ChartCalibration.TimeScale(g,10,15,1800,60,640,640));
        bad(()->new ChartCalibration.TimeScale(ChartCalibration.rejected("TEST"),10,310,1800,60,640,640));
        System.out.println(n+" chart calibration checks passed");
    }
}
