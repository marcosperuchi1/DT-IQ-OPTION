package br.dt.iqdemo;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class ReportProvider extends ContentProvider {
    private static final String AUTHORITY="br.dt.iqdemo.reports";
    private static final String DISPLAY_NAME="DT_IQ_DIAGNOSTICO.json";
    private static final long MAX_AGE_MS=24L*60L*60L*1000L;

    private static File dir(Context c){return new File(c.getCacheDir(),"dt_share");}
    static Uri create(Context c,String report) throws IOException {
        if(report==null || !report.trim().startsWith("{"))throw new IOException("Relatório indisponível");
        File folder=dir(c);
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Pasta indisponível");
        File[] old=folder.listFiles();
        long now=System.currentTimeMillis();
        if(old!=null)for(File f:old)if(now-f.lastModified()>MAX_AGE_MS)f.delete();
        String id=ReportId.create();
        File file=new File(folder,id+".json");
        try(FileOutputStream out=new FileOutputStream(file)){
            out.write(report.getBytes(StandardCharsets.UTF_8));
        }catch(IOException e){file.delete();throw e;}
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("report").appendPath(id).appendPath(DISPLAY_NAME).build();
    }
    static void clearFiles(Context c){
        File[] files=dir(c).listFiles();
        if(files!=null)for(File f:files)f.delete();
    }
    private File resolve(Uri uri) throws FileNotFoundException {
        List<String> parts=uri.getPathSegments();
        if(!"content".equals(uri.getScheme())||!AUTHORITY.equals(uri.getAuthority())
                ||parts.size()!=3||!"report".equals(parts.get(0))
                ||!ReportId.valid(parts.get(1))||!DISPLAY_NAME.equals(parts.get(2)))
            throw new FileNotFoundException("Relatório inválido");
        File f=new File(dir(getContext()),parts.get(1)+".json");
        if(!f.isFile())throw new FileNotFoundException("Relatório indisponível");
        return f;
    }
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri uri){try{resolve(uri);return "application/json";}catch(FileNotFoundException e){return null;}}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
        String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor cursor=new MatrixCursor(cols);
        try{
            File f=resolve(uri);Object[] row=new Object[cols.length];
            for(int i=0;i<cols.length;i++){
                if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]=DISPLAY_NAME;
                else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();
            }
            cursor.addRow(row);
        }catch(FileNotFoundException e){/* Invalid or expired URI returns no rows. */}
        return cursor;
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if(!"r".equals(mode))throw new FileNotFoundException("Somente leitura");
        return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException("Somente leitura");}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException("Somente leitura");}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException("Somente leitura");}
}
