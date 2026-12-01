package br.dt.iqdemo;
public final class ProjectionHandoffTest {
    private static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        ProjectionHandoff h=new ProjectionHandoff();
        ok(!h.consume(100));
        h.approve(100);ok(h.consume(100));ok(!h.consume(101));
        h.approve(200);ok(h.consume(3200));ok(!h.consume(3200));
        h.approve(300);ok(!h.consume(3301));ok(!h.consume(301));
        h.approve(400);h.cancel();ok(!h.consume(401));
        h.approve(500);ok(!h.consume(499));
        System.out.println("ProjectionHandoffTest OK");
    }
}
