package br.dt.iqdemo;

/** Single-use UI handoff, independent of the Android projection permission token. */
final class ProjectionHandoff {
    private static final long WINDOW_MS=3000L;
    private long at=-1L;
    void approve(long now){at=now;}
    boolean consume(long now){
        long approved=at;at=-1L;
        return approved>=0L&&now>=approved&&now-approved<=WINDOW_MS;
    }
    void cancel(){at=-1L;}
}
