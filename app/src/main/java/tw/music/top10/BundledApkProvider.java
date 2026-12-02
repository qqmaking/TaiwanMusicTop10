package tw.music.top10;
import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Read-only provider, accessible only with a temporary URI grant. */
public final class BundledApkProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    private File resolve(Uri uri)throws FileNotFoundException{
        if(getContext()==null||!((getContext().getPackageName()+".bundled").equals(uri.getAuthority()))||
           uri.getPathSegments().size()!=1||!BundledInstaller.FILE.equals(uri.getLastPathSegment()))
            throw new FileNotFoundException("Unknown APK");
        File f=BundledInstaller.cached(getContext());
        if(!f.isFile()||f.length()!=BundledInstaller.SIZE)throw new FileNotFoundException("Verified APK unavailable");
        return f;
    }
    @Override public String getType(Uri uri){return "application/vnd.android.package-archive";}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException("Read only");
        return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
        String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor cursor=new MatrixCursor(columns);
        try{File f=resolve(uri);Object[] row=new Object[columns.length];for(int i=0;i<columns.length;i++){
            if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))row[i]=BundledInstaller.FILE;
            else if(OpenableColumns.SIZE.equals(columns[i]))row[i]=f.length();
        }cursor.addRow(row);}catch(FileNotFoundException ignored){}
        return cursor;
    }
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String selection,String[] args){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues values,String selection,String[] args){throw new UnsupportedOperationException();}
}
