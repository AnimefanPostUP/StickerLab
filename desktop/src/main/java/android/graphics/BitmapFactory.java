package android.graphics;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

/** android.graphics.BitmapFactory (decoding: {@link BitmapFactoryImpl}). */
public class BitmapFactory {
    public static class Options {
        public boolean inJustDecodeBounds;
        public int inSampleSize = 1;
        public boolean inMutable;
        public boolean inScaled = true;
        public int inDensity;
        public int inTargetDensity;
        public Bitmap.Config inPreferredConfig = Bitmap.Config.ARGB_8888;
        public boolean inPremultiplied = true;
        public int outWidth;
        public int outHeight;
        public String outMimeType;
        public Bitmap.Config outConfig;
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length) { return decodeByteArray(data, offset, length, null); }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options opts) {
        return BitmapFactoryImpl.decodeByteArray(data, offset, length, opts);
    }

    public static Bitmap decodeFile(String pathName) { return decodeFile(pathName, null); }

    public static Bitmap decodeFile(String pathName, Options opts) {
        try {
            byte[] b = Files.readAllBytes(new File(pathName).toPath());
            return decodeByteArray(b, 0, b.length, opts);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeStream(InputStream is) { return decodeStream(is, null, null); }

    public static Bitmap decodeStream(InputStream is, Rect outPadding, Options opts) {
        if (is == null) return null;
        try {
            byte[] b = is.readAllBytes();
            return decodeByteArray(b, 0, b.length, opts);
        } catch (IOException e) {
            return null;
        }
    }
}
