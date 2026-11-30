package br.dt.iqdemo;
import java.util.UUID;
import java.util.regex.Pattern;

final class ReportId {
    private static final Pattern ID=Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private ReportId(){}
    static String create(){return UUID.randomUUID().toString();}
    static boolean valid(String id){return id!=null && ID.matcher(id).matches();}
}
