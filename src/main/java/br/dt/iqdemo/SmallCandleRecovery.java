package br.dt.iqdemo;
import java.util.*;

// Recovery requires visible colored pixels; never invents prices or candles.
final class SmallCandleRecovery {
    static List<ChartPixels.Body> recover(ChartPixels.Result base,List<ChartPixels.Body> small){
        ChartCalibration.Grid g=ChartCalibration.fit(base);
        if(!g.valid||g.missing.length==0||small.isEmpty())return Collections.emptyList();
        double[] widths=new double[base.bodies.size()];
        for(int i=0;i<widths.length;i++){ChartPixels.Body b=base.bodies.get(i);widths[i]=b.right-b.left+1;}
        Arrays.sort(widths);double median=widths[widths.length/2];
        ArrayList<ChartPixels.Body> accepted=new ArrayList<>();
        for(int slot:g.missing){
            double x=g.origin+g.step*slot;ChartPixels.Body unique=null;int candidates=0;
            for(ChartPixels.Body b:small){
                double width=b.right-b.left+1;
                if(Math.abs(b.center()-x)>Math.min(g.step*.20,Math.max(1.5,g.maxResidual+1)))continue;
                if(width<Math.max(3,median*.60)||width>Math.min(g.step*.8,median*1.5)||b.bodyBottom!=b.bodyTop||!b.small)continue;
                boolean overlap=false;
                for(ChartPixels.Body a:base.bodies)if(b.left<=a.right&&b.right>=a.left){overlap=true;break;}
                if(overlap)continue;
                candidates++;unique=b;
            }
            if(candidates==1)accepted.add(unique);
        }
        if(base.bodies.size()+accepted.size()>ChartPixels.MAX_BARS)return Collections.emptyList();
        ArrayList<ChartPixels.Body> merged=new ArrayList<>(base.bodies);merged.addAll(accepted);merged.sort(Comparator.comparingDouble(ChartPixels.Body::center));
        for(int i=1;i<merged.size();i++)if(merged.get(i).left<=merged.get(i-1).right)return Collections.emptyList();
        ChartPixels.Result candidate=new ChartPixels.Result(base.width,base.height,base.green,base.red,base.components,true,base.reason,merged);
        ChartCalibration.Grid after=ChartCalibration.fit(candidate);
        if(!after.valid||after.slots[after.slots.length-1]!=g.slots[g.slots.length-1]||Math.abs(after.step-g.step)>.05*g.step||after.missing.length!=g.missing.length-accepted.size())return Collections.emptyList();
        return accepted;
    }
}
