package app.peach.music;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsProvider;
import java.io.*;

/** A debug-only provider restricted to a private synthetic fixture directory. */
public final class TestDocumentsProvider extends DocumentsProvider {
    File directory;
    @Override public boolean onCreate(){directory=new File(getContext().getFilesDir(),"deletion-fixtures");return directory.mkdirs()||directory.isDirectory();}
    File file(String id) throws FileNotFoundException {
        if(!id.matches("[a-zA-Z0-9_-]+\\.wav"))throw new FileNotFoundException("Invalid test document");return new File(directory,id);
    }
    @Override public Cursor queryRoots(String[] projection){return new MatrixCursor(new String[]{DocumentsContract.Root.COLUMN_ROOT_ID});}
    @Override public Cursor queryChildDocuments(String parent,String[] projection,String sort){return new MatrixCursor(new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID});}
    @Override public Cursor queryDocument(String id,String[] projection) throws FileNotFoundException {
        if(id.startsWith("denied"))throw new SecurityException("Simulated expired grant");
        File file=file(id);String[] columns=projection==null?new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_FLAGS,DocumentsContract.Document.COLUMN_MIME_TYPE}:projection;
        MatrixCursor cursor=new MatrixCursor(columns);if(!file.exists())return cursor;
        MatrixCursor.RowBuilder row=cursor.newRow();for(String column:columns)row.add(switch(column){
            case DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME->id;
            case DocumentsContract.Document.COLUMN_FLAGS->id.startsWith("locked")?0:DocumentsContract.Document.FLAG_SUPPORTS_DELETE;
            case DocumentsContract.Document.COLUMN_MIME_TYPE->"audio/wav";
            case DocumentsContract.Document.COLUMN_SIZE->file.length();default->null;
        });return cursor;
    }
    @Override public ParcelFileDescriptor openDocument(String id,String mode,CancellationSignal signal) throws FileNotFoundException {return ParcelFileDescriptor.open(file(id),ParcelFileDescriptor.parseMode(mode));}
    @Override public void deleteDocument(String id) throws FileNotFoundException {
        if(id.startsWith("fail"))throw new FileNotFoundException("Simulated provider delete failure");
        if(!file(id).delete())throw new FileNotFoundException("Test document was not deleted");
    }
    @Override public boolean isChildDocument(String parent,String child){return true;}
}
