package com.maymi.keyboard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

public final class MayMiMediaContentProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    private File resolve(Uri uri) throws FileNotFoundException {
        String name=uri.getLastPathSegment();
        if(name==null||!name.matches("[A-Za-z0-9._-]+"))throw new FileNotFoundException("Invalid media name");
        File dir=new File(getContext().getCacheDir(),"maymi_media");
        try{
            File root=dir.getCanonicalFile();
            File file=new File(root,name).getCanonicalFile();
            if(!file.getParentFile().equals(root)||!file.isFile())throw new FileNotFoundException("Media not found");
            return file;
        }catch(java.io.IOException e){throw new FileNotFoundException("Media path unavailable");}
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException {
        if(!"r".equals(mode))throw new FileNotFoundException("Read-only media");
        return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri uri){
        String name=uri.getLastPathSegment();if(name==null)return "application/octet-stream";
        String lower=name.toLowerCase(java.util.Locale.ROOT);
        if(lower.endsWith(".gif"))return "image/gif";
        if(lower.endsWith(".webp"))return "image/webp";
        if(lower.endsWith(".png"))return "image/png";
        return "image/jpeg";
    }
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sortOrder){return null;}
    @Override public Uri insert(Uri uri,ContentValues values){return null;}
    @Override public int delete(Uri uri,String selection,String[] args){return 0;}
    @Override public int update(Uri uri,ContentValues values,String selection,String[] args){return 0;}
}
