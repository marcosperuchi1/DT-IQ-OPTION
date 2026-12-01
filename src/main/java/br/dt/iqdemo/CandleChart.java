package br.dt.iqdemo;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;

final class CandleChart extends View{
    private CandleCsv.Series series;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    CandleChart(Context c){super(c);setContentDescription("Gráfico dos últimos candles importados, por ordem das barras.");}
    void setSeries(CandleCsv.Series s){series=s;invalidate();}
    private void paint(int color,float size){p.setColor(color);p.setTextSize(size);p.setStrokeWidth(1.5f);p.setStyle(Paint.Style.FILL);}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
        canvas.drawColor(Color.rgb(245,248,249));paint(Color.rgb(30,47,63),12*d);
        if(series==null){canvas.drawText("Importe candles para visualizar",12*d,25*d,p);return;}
        int end=series.rows.size(),start=Math.max(0,end-60),n=end-start;float left=10*d,right=w-88*d,top=26*d,bottom=h-30*d;
        if(right<=left||bottom<=top)return;
        double hi=-Double.MAX_VALUE,lo=Double.MAX_VALUE;
        for(int i=start;i<end;i++){CandleCsv.Candle c=series.rows.get(i);hi=Math.max(hi,c.h.doubleValue());lo=Math.min(lo,c.l.doubleValue());}
        double range=hi-lo;if(range==0){range=Math.max(Math.abs(hi)*.0001,1e-10);lo-=range/2;hi+=range/2;}
        final double min=lo,span=hi-lo;
        for(int k=0;k<=4;k++){float y=top+(bottom-top)*k/4;paint(Color.rgb(210,220,225),10*d);canvas.drawLine(left,y,right,y,p);paint(Color.rgb(65,82,98),10*d);canvas.drawText(String.format(Locale.ROOT,"%.7g",hi-span*k/4),right+4*d,y+3*d,p);}
        float step=(right-left)/n,body=Math.max(1,step*.62f);
        for(int i=start;i<end;i++){
            CandleCsv.Candle c=series.rows.get(i);float x=left+(i-start+.5f)*step;
            if(i>start&&!StrategyEngine.contiguous(series,i-1,i)){paint(Color.rgb(183,129,33),10*d);canvas.drawLine(x-step*.5f,top,x-step*.5f,bottom,p);}
            paint(c.c.compareTo(c.o)>=0?Color.rgb(16,127,99):Color.rgb(188,64,64),10*d);
            float high=y(c.h.doubleValue(),min,span,top,bottom),low=y(c.l.doubleValue(),min,span,top,bottom),o=y(c.o.doubleValue(),min,span,top,bottom),close=y(c.c.doubleValue(),min,span,top,bottom);
            canvas.drawLine(x,high,x,low,p);canvas.drawRect(x-body/2,Math.min(o,close),x+body/2,Math.max(Math.min(o,close)+1,Math.max(o,close)),p);
        }
        paint(Color.rgb(30,47,63),11*d);canvas.drawText("Últimos "+n+" candles | ordem das barras",left,16*d,p);canvas.drawText("UTC: "+series.rows.get(start).time.toString().substring(11,19)+" até "+series.rows.get(end-1).time.toString().substring(11,19),left,h-9*d,p);
    }
    private float y(double value,double min,double span,float top,float bottom){return bottom-(float)((value-min)/span)*(bottom-top);}
}
