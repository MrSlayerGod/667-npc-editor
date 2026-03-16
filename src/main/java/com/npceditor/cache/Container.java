package com.npceditor.cache;

import java.io.*;
import java.util.Arrays;
import java.util.zip.*;

/**
 * Handles RS2 cache container format:
 *   1 byte  - compression type (0=none, 1=bzip2, 2=gzip)
 *   4 bytes - compressed length
 *   4 bytes - decompressed length (only if compressed)
 *   N bytes - data
 */
public class Container {

    public static final int COMPRESSION_NONE = 0;
    public static final int COMPRESSION_BZIP2 = 1;
    public static final int COMPRESSION_GZIP = 2;

    private int compressionType;
    private byte[] data;

    public Container(int compressionType, byte[] data) {
        this.compressionType = compressionType;
        this.data = data;
    }

    public int getCompressionType() {
        return compressionType;
    }

    public byte[] getData() {
        return data;
    }

    /**
     * Decodes a container from raw cache data.
     */
    public static Container decode(byte[] raw) throws IOException {
        RSInputStream stream = new RSInputStream(raw);
        int compressionType = stream.readUnsignedByte();
        int compressedLength = stream.readInt();

        if (compressionType == COMPRESSION_NONE) {
            byte[] data = stream.readBytes(compressedLength);
            return new Container(COMPRESSION_NONE, data);
        }

        int decompressedLength = stream.readInt();
        byte[] compressed = stream.readBytes(compressedLength);
        byte[] decompressed;

        if (compressionType == COMPRESSION_BZIP2) {
            decompressed = decompressBzip2(compressed, decompressedLength);
        } else if (compressionType == COMPRESSION_GZIP) {
            decompressed = decompressGzip(compressed, decompressedLength);
        } else {
            throw new IOException("Unknown compression type: " + compressionType);
        }

        return new Container(compressionType, decompressed);
    }

    /**
     * Encodes the container back into raw cache format.
     */
    public byte[] encode() throws IOException {
        RSOutputStream out = new RSOutputStream();
        out.writeByte(compressionType);

        if (compressionType == COMPRESSION_NONE) {
            out.writeInt(data.length);
            out.writeBytes(data);
        } else {
            byte[] compressed;
            if (compressionType == COMPRESSION_BZIP2) {
                compressed = compressBzip2(data);
            } else if (compressionType == COMPRESSION_GZIP) {
                compressed = compressGzip(data);
            } else {
                throw new IOException("Unknown compression type: " + compressionType);
            }
            out.writeInt(compressed.length);
            out.writeInt(data.length);
            out.writeBytes(compressed);
        }

        return out.toByteArray();
    }

    private static byte[] decompressGzip(byte[] compressed, int decompressedLength) throws IOException {
        byte[] decompressed = new byte[decompressedLength];
        try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
            int totalRead = 0;
            while (totalRead < decompressedLength) {
                int read = gis.read(decompressed, totalRead, decompressedLength - totalRead);
                if (read == -1) break;
                totalRead += read;
            }
        }
        return decompressed;
    }

    private static byte[] compressGzip(byte[] data) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gos = new GZIPOutputStream(baos)) {
            gos.write(data);
        }
        return baos.toByteArray();
    }

    /**
     * RS2 uses a modified BZIP2 format (missing the "BZ" header magic).
     * We prepend it for decompression and strip it for compression.
     */
    private static byte[] decompressBzip2(byte[] compressed, int decompressedLength) throws IOException {
        // RS2 BZIP2 is missing the 2-byte "BZ" magic header
        byte[] withHeader = new byte[compressed.length + 4];
        withHeader[0] = 'B';
        withHeader[1] = 'Z';
        withHeader[2] = 'h';
        withHeader[3] = '1';
        System.arraycopy(compressed, 0, withHeader, 4, compressed.length);

        byte[] decompressed = new byte[decompressedLength];
        try {
            // Use Apache-compatible manual bzip2 decompression
            // Since we can't rely on external libs, implement a simpler fallback
            InputStream bais = new ByteArrayInputStream(withHeader);
            org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream bzis =
                new org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream(bais);
            int totalRead = 0;
            while (totalRead < decompressedLength) {
                int read = bzis.read(decompressed, totalRead, decompressedLength - totalRead);
                if (read == -1) break;
                totalRead += read;
            }
            bzis.close();
        } catch (NoClassDefFoundError e) {
            // Fallback: try using Java's built-in if commons-compress unavailable
            // This path handles caches that only use gzip
            throw new IOException("BZIP2 decompression requires Apache Commons Compress on classpath. " +
                "Most 667 caches use GZIP. If your cache uses BZIP2, add commons-compress dependency.", e);
        }
        return decompressed;
    }

    private static byte[] compressBzip2(byte[] data) throws IOException {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream bzos =
                new org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream(baos, 1);
            bzos.write(data);
            bzos.close();
            byte[] full = baos.toByteArray();
            // Strip the "BZ" magic header (4 bytes: BZh1)
            return Arrays.copyOfRange(full, 4, full.length);
        } catch (NoClassDefFoundError e) {
            throw new IOException("BZIP2 compression requires Apache Commons Compress on classpath.", e);
        }
    }
}
