package com.dakres.jard;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.print.PdfPrinter;
import android.print.PrintAttributes;
import android.print.PrintManager;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileInputStream;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    WebView w;
    String pendingText = "";
    String pickKind = "";
    File pendingFile = null;

    public class Bridge {
        @JavascriptInterface
        public void share(final String t) {
            runOnUiThread(new Runnable() {
                public void run() {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TEXT, t);
                    startActivity(Intent.createChooser(i, "مشاركة"));
                }
            });
        }

        @JavascriptInterface
        public void print() {
            runOnUiThread(new Runnable() {
                public void run() {
                    PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
                    pm.print("jard", w.createPrintDocumentAdapter("jard"), null);
                }
            });
        }

        @JavascriptInterface
        public void sharePdf(final String name) {
            runOnUiThread(new Runnable() {
                public void run() {
                    makePdf(name, 1);
                }
            });
        }

        @JavascriptInterface
        public void savePdf(final String name) {
            runOnUiThread(new Runnable() {
                public void run() {
                    makePdf(name, 2);
                }
            });
        }

        @JavascriptInterface
        public void saveFile(final String name, final String mime, final String text) {
            runOnUiThread(new Runnable() {
                public void run() {
                    pendingText = text;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType(mime);
                    i.putExtra(Intent.EXTRA_TITLE, name);
                    startActivityForResult(i, 1);
                }
            });
        }

        @JavascriptInterface
        public void openFile(final String kind) {
            runOnUiThread(new Runnable() {
                public void run() {
                    pickKind = kind;
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, 2);
                }
            });
        }
    }

    void makePdf(final String name, final int mode) {
        File dir = new File(getCacheDir(), "pdf");
        dir.mkdirs();
        final File f = new File(dir, name);
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setResolution(new PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                .setMinMargins(new PrintAttributes.Margins(470, 550, 470, 630))
                .build();
        Toast.makeText(this, "جاري إنشاء PDF...", Toast.LENGTH_SHORT).show();
        PdfPrinter.print(w.createPrintDocumentAdapter(name), attrs, f, new PdfPrinter.Done() {
            public void ok() {
                runOnUiThread(new Runnable() {
                    public void run() {
                        finishPdf(f, mode);
                    }
                });
            }

            public void fail() {
                runOnUiThread(new Runnable() {
                    public void run() {
                        Toast.makeText(MainActivity.this, "تعذر إنشاء PDF", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    void finishPdf(File f, int mode) {
        try {
            if (mode == 1) {
                Uri u = FileProvider.getUriForFile(this, "com.dakres.jard.fileprovider", f);
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("application/pdf");
                i.putExtra(Intent.EXTRA_STREAM, u);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, "مشاركة PDF"));
            } else {
                pendingFile = f;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/pdf");
                i.putExtra(Intent.EXTRA_TITLE, f.getName());
                startActivityForResult(i, 3);
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذر فتح خيارات الحفظ أو المشاركة", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int rc, int res, Intent data) {
        super.onActivityResult(rc, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        try {
            if (rc == 1) {
                OutputStream os = getContentResolver().openOutputStream(u);
                os.write(pendingText.getBytes("UTF-8"));
                os.close();
                Toast.makeText(this, "تم حفظ الملف", Toast.LENGTH_LONG).show();
            } else if (rc == 3 && pendingFile != null) {
                InputStream in = new FileInputStream(pendingFile);
                OutputStream out = getContentResolver().openOutputStream(u);
                byte[] bb = new byte[8192];
                int k;
                while ((k = in.read(bb)) > 0) out.write(bb, 0, k);
                in.close();
                out.close();
                Toast.makeText(this, "تم حفظ PDF", Toast.LENGTH_LONG).show();
            } else if (rc == 2) {
                InputStream is = getContentResolver().openInputStream(u);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                int n;
                while ((n = is.read(b)) > 0) bo.write(b, 0, n);
                is.close();
                final String js = "onPicked(" + JSONObject.quote(bo.toString("UTF-8")) + "," + JSONObject.quote(pickKind) + ")";
                w.post(new Runnable() {
                    public void run() {
                        w.evaluateJavascript(js, null);
                    }
                });
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذر قراءة أو كتابة الملف", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        w = new WebView(this);
        setContentView(w);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        w.setWebViewClient(new WebViewClient());
        w.setWebChromeClient(new WebChromeClient());
        w.addJavascriptInterface(new Bridge(), "Android");
        w.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        finish();
    }
}
