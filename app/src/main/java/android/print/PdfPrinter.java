package android.print;

import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import java.io.File;

public class PdfPrinter {
    public interface Done {
        void ok();
        void fail();
    }

    public static void print(final PrintDocumentAdapter ad, PrintAttributes attrs, final File file, final Done done) {
        ad.onStart();
        ad.onLayout(null, attrs, null, new PrintDocumentAdapter.LayoutResultCallback() {
            @Override
            public void onLayoutFinished(PrintDocumentInfo info, boolean changed) {
                try {
                    final ParcelFileDescriptor pfd = ParcelFileDescriptor.open(file,
                            ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
                    ad.onWrite(new PageRange[]{PageRange.ALL_PAGES}, pfd, new CancellationSignal(),
                            new PrintDocumentAdapter.WriteResultCallback() {
                                @Override
                                public void onWriteFinished(PageRange[] pages) {
                                    try { pfd.close(); } catch (Exception e) { }
                                    ad.onFinish();
                                    done.ok();
                                }

                                @Override
                                public void onWriteFailed(CharSequence error) {
                                    try { pfd.close(); } catch (Exception e) { }
                                    ad.onFinish();
                                    done.fail();
                                }
                            });
                } catch (Exception e) {
                    done.fail();
                }
            }

            @Override
            public void onLayoutFailed(CharSequence error) {
                done.fail();
            }
        }, null);
    }
}
