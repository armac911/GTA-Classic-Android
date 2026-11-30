package com.androgaming.gta1;

import java.io.*;
import java.util.Locale;
import java.util.zip.*;

/** Reads standard ZIPs and the original Windows self-extracting ZIP without executing it. */
final class InstallerImport {
    private static final long LIMIT = 512L * 1024 * 1024;

    static void extract(File archive, File stage) throws IOException {
        try (FileInputStream file = new FileInputStream(archive)) {
            // Android's ZipFile expects a local header at offset zero. The Rockstar
            // installer begins with a DOS/PE stub; locate the embedded ZIP instead.
            byte[] prefix = new byte[(int)Math.min(archive.length(), 1024 * 1024L)];
            new DataInputStream(file).readFully(prefix);
            int offset = -1;
            boolean exe = prefix.length >= 2 && prefix[0] == 'M' && prefix[1] == 'Z';
            for (int i = 0; i + 30 <= prefix.length && (exe || i == 0); i++) {
                if (prefix[i] == 'P' && prefix[i+1] == 'K' && prefix[i+2] == 3 && prefix[i+3] == 4) {
                    int nameLen = (prefix[i+26] & 255) | ((prefix[i+27] & 255) << 8);
                    if (nameLen > 0 && nameLen <= 4096 && i + 30 + nameLen <= prefix.length) {
                        offset = i; break;
                    }
                }
            }
            if (offset < 0) throw new ZipException("No embedded ZIP header found");
            file.getChannel().position(offset);
            boolean first = false, second = false;
            byte[] buf = new byte[65536];
            try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(file))) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName().replace('\\', '/');
                    name = name.substring(name.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
                    boolean a = name.equals("data1.cab"), b = name.equals("data2.cab");
                    if ((a && first) || (b && second)) throw new ZipException("Duplicate cabinet");
                    long count = 0;
                    try (OutputStream out = (a || b) ? new FileOutputStream(new File(stage, name)) : null) {
                        int n;
                        while ((n = zip.read(buf)) != -1) {
                            count += n;
                            if (count > LIMIT) throw new ZipException("ZIP entry exceeds size limit");
                            if (out != null) out.write(buf, 0, n);
                        }
                    }
                    zip.closeEntry();
                    if (a) first = true;
                    if (b) second = true;
                    if (first && second) return;
                }
            }
            throw new ZipException("Missing data1.cab or data2.cab");
        }
    }

    // Standalone desktop test of the exact importer used on Android.
    public static void main(String[] args) throws IOException {
        File dest = new File(args[1]);
        if (!dest.isDirectory() && !dest.mkdirs()) throw new IOException("Cannot create output directory");
        extract(new File(args[0]), dest);
        System.out.println("PASS: both cabinets extracted");
    }
}
