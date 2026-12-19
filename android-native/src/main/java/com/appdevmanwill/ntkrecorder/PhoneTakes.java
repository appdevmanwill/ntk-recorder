package com.appdevmanwill.ntkrecorder;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import java.io.*;
import java.util.*;

final class PhoneTakes {
    static final String PATH="Music/NTK Recorder/";
    private static final Uri AUDIO=MediaStore.Audio.Media.getContentUri("external_primary");
    private static final String ID=MediaStore.Audio.Media._ID, NAME=MediaStore.MediaColumns.DISPLAY_NAME,
        SIZE=MediaStore.MediaColumns.SIZE, UPDATED=MediaStore.MediaColumns.DATE_MODIFIED, REL=MediaStore.MediaColumns.RELATIVE_PATH,
        PENDING=MediaStore.MediaColumns.IS_PENDING;
    static final class Entry {
        final File file; final Uri uri; final String name; final long bytes, updated;
        Entry(File f){file=f;uri=null;name=f.getName();bytes=f.length();updated=f.lastModified();}
        Entry(Uri u,String n,long b,long t){file=null;uri=u;name=n;bytes=b;updated=t;}
        boolean shared(){return uri!=null;}
        boolean same(Entry x){return x!=null&&(shared()?uri.equals(x.uri):file.equals(x.file));}
    }
    static final class Pair {final Entry raw,clean;Pair(Entry a,Entry b){raw=a;clean=b;}}
    static boolean available(){return Build.VERSION.SDK_INT>=29;}
    private static Uri stage(ContentResolver cr, File src, Collection<Uri> rows)throws IOException {
        ContentValues v=new ContentValues();v.put(NAME,src.getName());v.put(MediaStore.MediaColumns.MIME_TYPE,"audio/wav");v.put(REL,PATH);v.put(PENDING,1);
        Uri u=cr.insert(AUDIO,v);if(u==null)throw new IOException("No shared recording destination");rows.add(u);
        try(InputStream in=new FileInputStream(src);OutputStream out=cr.openOutputStream(u,"w")){
            if(out==null)throw new IOException("No shared audio output");
            byte[] b=new byte[32768];int n;long written=0;while((n=in.read(b))!=-1){out.write(b,0,n);written+=n;}out.flush();
            if(written<44||written!=src.length())throw new IOException("Incomplete shared audio output");
        }
        android.os.ParcelFileDescriptor handle=cr.openFileDescriptor(u,"r");
        if(handle==null)throw new IOException("Cannot reopen saved take");
        try(android.os.ParcelFileDescriptor fd=handle){if(fd.getStatSize()!=src.length())throw new IOException("Saved take differs in size");}
        return u;
    }
    static Pair save(Context app,File raw,File clean)throws IOException {
        if(!available())return new Pair(new Entry(raw),clean==null?null:new Entry(clean));
        ContentResolver cr=app.getContentResolver();ArrayList<Uri> rows=new ArrayList<>();
        final Uri a,b;
        Entry first,second;
        try{
            a=stage(cr,raw,rows);b=clean==null?null:stage(cr,clean,rows);
            ContentValues publish=new ContentValues();publish.put(PENDING,0);
            for(Uri u:rows)if(cr.update(u,publish,null,null)!=1)throw new IOException("Cannot publish saved take");
            first=read(cr,a);second=b==null?null:read(cr,b);
            if(first==null||(b!=null&&second==null))throw new IOException("Cannot confirm shared take");
        }catch(Exception e){
            for(Uri u:rows)try{cr.delete(u,null,null);}catch(RuntimeException ignored){}
            throw new IOException("The phone folder could not be updated. Recorder kept the WAV.",e);
        }
        removeScratch(raw);removeScratch(clean);
        return new Pair(first,second);
    }
    private static void removeScratch(File f){if(f!=null)try{f.delete();}catch(RuntimeException ignored){}}
    static Entry read(ContentResolver cr,Uri u){
        try(Cursor c=cr.query(u,new String[]{NAME,SIZE,UPDATED},null,null,null)){
            if(c==null||!c.moveToFirst())return null;
            return new Entry(u,c.getString(0),c.getLong(1),c.getLong(2)*1000L);
        }
    }
    static List<Entry> list(Context app, File folder){
        ArrayList<Entry> out=new ArrayList<>();
        if(available()){
            String owner=MediaStore.MediaColumns.OWNER_PACKAGE_NAME;
            try(Cursor c=app.getContentResolver().query(AUDIO,new String[]{ID,NAME,SIZE,UPDATED},REL+"=? AND "+PENDING+"=0 AND "+owner+"=?",new String[]{PATH,app.getPackageName()},UPDATED+" DESC")){
                if(c!=null)while(c.moveToNext()){String n=c.getString(1);if(n!=null&&n.toLowerCase(Locale.ROOT).endsWith(".wav"))out.add(new Entry(ContentUris.withAppendedId(AUDIO,c.getLong(0)),n,c.getLong(2),c.getLong(3)*1000L));}
            }catch(RuntimeException ignored){}
        }
        File[] files=folder.listFiles(f->f.isFile()&&f.getName().endsWith(".wav"));
        if(files!=null)for(File f:files)out.add(new Entry(f));
        out.sort((a,b)->Long.compare(b.updated,a.updated));return out;
    }
    static Entry rename(Context app,File folder,Entry f,String name)throws IOException {
        if(f.shared()){
            ContentResolver cr=app.getContentResolver();
            for(Entry e:list(app,folder))if(e.shared()&&!e.same(f)&&name.equalsIgnoreCase(e.name))throw new IOException("That name is already in use.");
            ContentValues values=new ContentValues();values.put(NAME,name);
            if(cr.update(f.uri,values,null,null)!=1)throw new IOException("Could not rename this recording.");
            Entry result=read(cr,f.uri);if(result==null)throw new IOException("Could not read the new name.");return result;
        }
        File target=new File(folder,name);
        if(!f.file.getCanonicalFile().getParentFile().equals(folder.getCanonicalFile())||!target.getCanonicalFile().getParentFile().equals(folder.getCanonicalFile()))throw new IOException("Choose a valid file name.");
        if(target.equals(f.file))return f;
        if(target.exists())throw new IOException("That name is already in use.");
        java.nio.file.Files.move(f.file.toPath(),target.toPath());return new Entry(target);
    }
    static boolean delete(Context app,File folder,Entry f){
        try{
            if(f.shared())return app.getContentResolver().delete(f.uri,null,null)==1;
            return f.file.getCanonicalFile().getParentFile().equals(folder.getCanonicalFile())&&f.file.delete();
        }catch(Exception e){return false;}
    }
}

