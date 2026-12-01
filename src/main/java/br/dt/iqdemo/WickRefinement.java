package br.dt.iqdemo;

// Secondary candidate extrema only. Never replace the original recognizer's geometry.
final class WickRefinement {
    static final class Result {
        final int[] top,bottom;final boolean[] valid;int evaluated,extended;
        Result(int n){top=new int[n];bottom=new int[n];valid=new boolean[n];}
    }
    private static boolean row(byte[] mask,int w,int y,int l,int r,int color){
        boolean seen=false;
        for(int x=l;x<=r;x++){
            int v=mask[y*w+x];
            if(v!=0&&v!=color)return false;
            if(v==color)seen=true;
        }
        return seen;
    }
    private static int edge(byte[] mask,int w,int h,int seed,int l,int r,int color,int direction){
        if(seed<=0||seed>=h-1||!row(mask,w,seed,l,r,color))return -1;
        int y=seed;
        for(;;){
            int next=y+direction;
            if(next<=0||next>=h-1)return -1;
            if(!row(mask,w,next,l,r,color))return y;
            if(Math.abs(next-seed)>h/4)return -1;
            y=next;
        }
    }
    static Result refine(ChartPixels.Result base,byte[] mask){
        if(base==null||!base.pattern||mask==null||mask.length!=base.width*base.height)return null;
        Result out=new Result(base.bodies.size());
        for(int i=0;i<base.bodies.size();i++){
            ChartPixels.Body b=base.bodies.get(i);
            out.top[i]=b.top;out.bottom[i]=b.bottom;
            if(b.small||b.left<=0||b.right>=base.width-1||b.top<=0||b.bottom>=base.height-1||b.top>b.bodyTop||b.bodyTop>b.bodyBottom||b.bodyBottom>b.bottom)continue;
            int radius=Math.max(1,(int)Math.round((b.right-b.left+1)*.15));
            int l=Math.max(b.left,(int)Math.floor(b.center())-radius),r=Math.min(b.right,(int)Math.ceil(b.center())+radius);
            int t=edge(mask,base.width,base.height,b.bodyTop,l,r,b.color,-1);
            int z=edge(mask,base.width,base.height,b.bodyBottom,l,r,b.color,1);
            if(t<0&&z<0)continue;
            out.valid[i]=true;out.evaluated++;
            if(t>=0&&t<b.top)out.top[i]=t;
            if(z>=0&&z>b.bottom)out.bottom[i]=z;
            if(out.top[i]!=b.top||out.bottom[i]!=b.bottom)out.extended++;
        }
        return out;
    }
}
