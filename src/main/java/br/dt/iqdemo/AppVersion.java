package br.dt.iqdemo;

import android.app.Application;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

/** Reads the installed package metadata; never substitutes a hardcoded release number. */
public final class AppVersion extends Application {
    private static String installedName="indisponível";
    private static long installedCode=-1L;
    @Override public void onCreate(){
        super.onCreate();
        try{
            PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
            if(info.versionName!=null&&!info.versionName.isEmpty())installedName=info.versionName;
            installedCode=Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
        }catch(PackageManager.NameNotFoundException|RuntimeException ignored){
            installedName="indisponível";installedCode=-1L;
        }
    }
    static String name(){return installedName;}
    static long code(){return installedCode;}
    static String display(){return installedName+(installedCode>=0?" (código "+installedCode+")":" (código indisponível)");}
}
