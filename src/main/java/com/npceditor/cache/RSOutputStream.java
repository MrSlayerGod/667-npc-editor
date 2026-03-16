package com.npceditor.cache;

import java.util.Arrays;

/**
 * Custom output stream for writing RuneScape binary data formats.
 */
public class  RSOutputStream {

    private byte[] buffer;
    private int position;

    public RSOutputStream(int capacity) {
        this.buffer = new byte[capacity];
        this.position = 0;
    }

    public RSOutputStream() {
        this(256);
    }

    private void ensureCapacity(int additional) {
        if (position + additional > buffer.length) {
            buffer = Arrays.copyOf(buffer, Math.max(buffer.length * 2, position + additional));
        }
    }

    public int getPosition() {
        return position;
    }

    public void writeByte(int value) {
        ensureCapacity(1);
        buffer[position++] = (byte) value;
    }

    public void writeShort(int value) {
        ensureCapacity(2);
        buffer[position++] = (byte) (value >> 8);
        buffer[position++] = (byte) value;
    }

    public void writeMedium(int value) {
        ensureCapacity(3);
        buffer[position++] = (byte) (value >> 16);
        buffer[position++] = (byte) (value >> 8);
        buffer[position++] = (byte) value;
    }

    public void writeInt(int value) {
        ensureCapacity(4);
        buffer[position++] = (byte) (value >> 24);
        buffer[position++] = (byte) (value >> 16);
        buffer[position++] = (byte) (value >> 8);
        buffer[position++] = (byte) value;
    }

    public void writeLong(long value) {
        writeInt((int) (value >> 32));
        writeInt((int) value);
    }

    public void writeString(String value) {
        ensureCapacity(value.length() + 1);
        for (int i = 0; i < value.length(); i++) {
            buffer[position++] = (byte) value.charAt(i);
        }
        buffer[position++] = 0;
    }

    public void writeSmart(int value) {
        if (value < 128) {
            writeByte(value);
        } else {
            writeShort(value + 32768);
        }
    }

    public void writeBigSmart(int value) {
        if (value == -1) {
            writeShort(32767);
        } else if (value < 32767) {
            writeShort(value);
        } else {
            writeInt(value | 0x80000000);
        }
    }

    public void writeBytes(byte[] data) {
        writeBytes(data, 0, data.length);
    }

    public void writeBytes(byte[] data, int offset, int length) {
        ensureCapacity(length);
        System.arraycopy(data, offset, buffer, position, length);
        position += length;
    }

    public byte[] toByteArray() {
        return Arrays.copyOf(buffer, position);
    }
}
