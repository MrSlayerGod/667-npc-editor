package com.npceditor.cache;

/**
 * Custom input stream for reading RuneScape binary data formats.
 * Handles unsigned types and RuneScape-specific encodings.
 */
public class RSInputStream {

    private final byte[] buffer;
    private int position;

    public RSInputStream(byte[] buffer) {
        this.buffer = buffer;
        this.position = 0;
    }

    public int remaining() {
        return buffer.length - position;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public int length() {
        return buffer.length;
    }

    public byte[] getBuffer() {
        return buffer;
    }

    public int readUnsignedByte() {
        return buffer[position++] & 0xFF;
    }

    public int readByte() {
        return buffer[position++];
    }

    public int readUnsignedShort() {
        int value = ((buffer[position] & 0xFF) << 8) | (buffer[position + 1] & 0xFF);
        position += 2;
        return value;
    }

    public int readShort() {
        int value = (buffer[position] << 8) | (buffer[position + 1] & 0xFF);
        position += 2;
        return value;
    }

    public int readMedium() {
        int value = ((buffer[position] & 0xFF) << 16) |
                    ((buffer[position + 1] & 0xFF) << 8) |
                    (buffer[position + 2] & 0xFF);
        position += 3;
        return value;
    }

    public int readInt() {
        int value = ((buffer[position] & 0xFF) << 24) |
                    ((buffer[position + 1] & 0xFF) << 16) |
                    ((buffer[position + 2] & 0xFF) << 8) |
                    (buffer[position + 3] & 0xFF);
        position += 4;
        return value;
    }

    public long readLong() {
        long upper = readInt() & 0xFFFFFFFFL;
        long lower = readInt() & 0xFFFFFFFFL;
        return (upper << 32) | lower;
    }

    public String readString() {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = readUnsignedByte()) != 0) {
            sb.append((char) b);
        }
        return sb.toString();
    }

    /**
     * Reads a RuneScape "smart" value - either 1 or 2 bytes.
     */
    public int readSmart() {
        int peek = buffer[position] & 0xFF;
        if (peek < 128) {
            return readUnsignedByte();
        } else {
            return readUnsignedShort() - 32768;
        }
    }

    /**
     * Reads a "big smart" - either 2 or 4 bytes, for large values.
     */
    public int readBigSmart() {
        if ((buffer[position] & 0xFF) >= 128) {
            return readInt() & 0x7FFFFFFF;
        } else {
            int value = readUnsignedShort();
            return value == 32767 ? -1 : value;
        }
    }

    public byte[] readBytes(int length) {
        byte[] data = new byte[length];
        System.arraycopy(buffer, position, data, 0, length);
        position += length;
        return data;
    }

    public void skip(int count) {
        position += count;
    }
}
