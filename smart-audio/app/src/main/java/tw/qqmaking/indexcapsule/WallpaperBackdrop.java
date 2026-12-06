package tw.qqmaking.indexcapsule;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import java.io.*;
final class WallpaperBackdrop {
 static File file(Context c){return new File(c.getFilesDir(),"lock_wallpaper.jpg");}
 static void importPhoto(Context c,Uri uri)throws IOException{
  BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
  try(InputStream in=c.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("無法開啟圖片");BitmapFactory.decodeStream(in,null,opts);}
  if(opts.outWidth<=0||opts.outHeight<=0)throw new IOException("不是有效圖片");
  int sample=1;while(Math.max(opts.outWidth,opts.outHeight)/sample>3000)sample*=2;
  opts.inJustDecodeBounds=false;opts.inSampleSize=sample;opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
  Bitmap image;try(InputStream in=c.getContentResolver().openInputStream(uri)){image=BitmapFactory.decodeStream(in,null,opts);}
  if(image==null)throw new IOException("無法解碼圖片");
  android.util.AtomicFile target=new android.util.AtomicFile(file(c));FileOutputStream out=null;
  try{out=target.startWrite();if(!image.compress(Bitmap.CompressFormat.JPEG,93,out))throw new IOException("無法儲存圖片");target.finishWrite(out);out=null;}
  finally{if(out!=null)target.failWrite(out);image.recycle();}
 }
}
