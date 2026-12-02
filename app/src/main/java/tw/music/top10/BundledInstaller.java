package tw.music.top10;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.ClipData;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;

/** Install only the pinned, unmodified NewPipe APK after explicit user confirmation. */
final class BundledInstaller {
    static final int REQUEST_UNKNOWN_SOURCE=4101, REQUEST_INSTALL=4102;
    static final String FILE="NewPipe_v0.29.3.apk";
    static final String HASH="0ab2b9b5103bd3173cb4540f9a2fe660d93a44ac17254e7d13b26d1d8f012192";
    static final long SIZE=16980865L;
    private static final AtomicBoolean busy=new AtomicBoolean(false);
    static File cached(android.content.Context context){return new File(context.getCacheDir(),FILE);}

    static void prompt(Activity a){
        if(Ui.installed(a)){Ui.setup(a);return;}
        new AlertDialog.Builder(a).setTitle("內建背景播放器")
            .setMessage("安裝包內已附官方 NewPipe v0.29.3，無需再下載。Android 需要你確認安裝另一個 App，並可能要求允許此來源安裝應用程式。已安裝者不會被覆蓋。")
            .setPositiveButton("安裝內建播放器",(d,w)->install(a))
            .setNeutralButton("授權資訊",(d,w)->notice(a))
            .setNegativeButton("稍後",null).show();
    }
    static void notice(Activity a){
        new AlertDialog.Builder(a).setTitle("NewPipe v0.29.3 · GPLv3")
            .setMessage("本 App 內附未修改的官方安裝包，保留原始簽章。\n原始碼：https://github.com/TeamNewPipe/NewPipe/tree/v0.29.3\n本 App 非 NewPipe 官方產品。")
            .setPositiveButton("複製原始碼網址",(d,w)->Ui.copy(a,"https://github.com/TeamNewPipe/NewPipe/tree/v0.29.3"))
            .setNegativeButton("關閉",null).show();
    }
    static void install(Activity a){
        if(a.isFinishing()||a.isDestroyed())return;
        if(Ui.installed(a)){Toast.makeText(a,"NewPipe 已安裝，無需重複安裝",Toast.LENGTH_SHORT).show();Ui.setup(a);return;}
        if(!a.getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(a).setTitle("允許此來源安裝")
                .setMessage("請在 Android 系統設定中允許「台灣音樂 TOP 10」安裝應用程式。返回後會再次檢查權限。")
                .setPositiveButton("開啟系統設定",(d,w)->{
                    try{a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),REQUEST_UNKNOWN_SOURCE);}
                    catch(Exception e){Toast.makeText(a,"系統未提供此安裝權限設定",Toast.LENGTH_LONG).show();}
                }).setNegativeButton("取消",null).show();return;
        }
        if(!busy.compareAndSet(false,true))return;
        ProgressDialog progress=new ProgressDialog(a);progress.setMessage("正在驗證內建播放器…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
        new Thread(()->{
            String error=null;File apk=cached(a.getApplicationContext()),tmp=new File(apk.getParentFile(),FILE+".tmp");
            try{
                MessageDigest hash=MessageDigest.getInstance("SHA-256");long count=0;
                try(InputStream in=a.getApplicationContext().getAssets().open(FILE);FileOutputStream out=new FileOutputStream(tmp)){
                    byte[] buffer=new byte[65536];int n;
                    while((n=in.read(buffer))!=-1){count+=n;if(count>SIZE)throw new IOException("Unexpected APK size");hash.update(buffer,0,n);out.write(buffer,0,n);}
                    out.getFD().sync();
                }
                StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                if(count!=SIZE||!HASH.equals(hex.toString()))throw new SecurityException("APK SHA-256 mismatch");
                PackageInfo info=a.getPackageManager().getPackageArchiveInfo(tmp.getAbsolutePath(),0);
                if(info==null||!Ui.NEWPIPE.equals(info.packageName)){
                    // Some package managers require a filename ending with .apk.
                    if(apk.exists()&&!apk.delete())throw new IOException("Unable to replace cache");
                    if(!tmp.renameTo(apk))throw new IOException("Unable to cache APK");
                    info=a.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),0);
                    if(info==null||!Ui.NEWPIPE.equals(info.packageName)){apk.delete();throw new SecurityException("Unexpected APK package");}
                }else{
                    if(apk.exists()&&!apk.delete())throw new IOException("Unable to replace cache");
                    if(!tmp.renameTo(apk))throw new IOException("Unable to cache APK");
                }
            }catch(Exception e){error=e.getClass().getSimpleName();tmp.delete();apk.delete();}
            final String failure=error;a.runOnUiThread(()->{
                busy.set(false);if(!a.isDestroyed()&&!a.isFinishing()){
                    progress.dismiss();
                    if(failure!=null){Toast.makeText(a,"內建 APK 驗證失敗："+failure,Toast.LENGTH_LONG).show();return;}
                    if(Ui.installed(a)){Ui.setup(a);return;}
                    Uri uri=Uri.parse("content://"+a.getPackageName()+".bundled/"+FILE);
                    Intent i=new Intent(Intent.ACTION_INSTALL_PACKAGE);
                    i.setDataAndType(uri,"application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setClipData(ClipData.newRawUri("NewPipe APK",uri));
                    i.putExtra(Intent.EXTRA_RETURN_RESULT,true);
                    try{a.startActivityForResult(i,REQUEST_INSTALL);}
                    catch(Exception e){Toast.makeText(a,"系統拒絕開啟安裝程式",Toast.LENGTH_LONG).show();}
                }
            });
        },"bundled-apk-verification").start();
    }
    static void onResult(Activity a,int requestCode){
        if(requestCode==REQUEST_UNKNOWN_SOURCE){
            if(a.getPackageManager().canRequestPackageInstalls())install(a);
            else Toast.makeText(a,"尚未允許安裝；可稍後從 App 設定重試",Toast.LENGTH_LONG).show();
        }else if(requestCode==REQUEST_INSTALL&&Ui.installed(a)){
            cached(a).delete();
            Ui.setup(a);
        }
    }
}
