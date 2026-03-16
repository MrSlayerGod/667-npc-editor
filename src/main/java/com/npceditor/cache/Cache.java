package com.npceditor.cache;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

public class Cache {

    public static final int SECTOR_SIZE = 520;
    public static final int HEADER_SIZE = 8;
    public static final int EXPANDED_HEADER_SIZE = 10;
    public static final int DATA_SIZE = 512;
    public static final int EXPANDED_DATA_SIZE = 510;
    public static final int INDEX_ENTRY_SIZE = 6;
    public static final int META_INDEX = 255;
    public static final int NPC_INDEX = 18;

    private final Path cacheDir;
    private RandomAccessFile dataFile;
    private RandomAccessFile[] indexFiles;
    private RandomAccessFile metaIndexFile;
    private int indexCount;

    public Cache(Path cacheDir) {
        this.cacheDir = cacheDir;
    }

    public void open() throws IOException {
        // 1. Validate Data File
        Path dataPath = cacheDir.resolve("main_file_cache.dat2");
        if (!Files.exists(dataPath)) {
            throw new IOException("Missing main_file_cache.dat2 in " + cacheDir.toAbsolutePath());
        }
        dataFile = new RandomAccessFile(dataPath.toFile(), "rw");

        // 2. Validate Meta Index (The 255 Reference Table)
        Path metaPath = cacheDir.resolve("main_file_cache.idx255");
        if (!Files.exists(metaPath)) {
            throw new IOException("Missing main_file_cache.idx255! " +
                    "Make sure you selected the folder containing the .dat2 and .idx files.");
        }
        metaIndexFile = new RandomAccessFile(metaPath.toFile(), "rw");

        // 3. Dynamically count and load indices
        // We look for any main_file_cache.idxN where N is 0-254
        List<RandomAccessFile> indices = new ArrayList<>();
        for (int i = 0; i < 255; i++) {
            Path idxPath = cacheDir.resolve("main_file_cache.idx" + i);
            if (Files.exists(idxPath)) {
                indices.add(new RandomAccessFile(idxPath.toFile(), "rw"));
            } else {
                // In many caches, indices are sequential. If we hit a gap, we can stop,
                // but some custom caches have gaps, so we continue checking just in case.
                indices.add(null);
            }
        }

        // Clean up trailing nulls to get accurate count
        while (!indices.isEmpty() && indices.get(indices.size() - 1) == null) {
            indices.remove(indices.size() - 1);
        }

        this.indexFiles = indices.toArray(new RandomAccessFile[0]);
        this.indexCount = indexFiles.length;
    }

    public void close() throws IOException {
        if (dataFile != null) dataFile.close();
        if (metaIndexFile != null) metaIndexFile.close();
        if (indexFiles != null) {
            for (RandomAccessFile f : indexFiles) {
                if (f != null) f.close();
            }
        }
    }

    public int getEntryCount(int indexId) throws IOException {
        RandomAccessFile idx = getIndexFile(indexId);
        if (idx == null) return 0;
        return (int) (idx.length() / INDEX_ENTRY_SIZE);
    }

    public byte[] read(int indexId, int archiveId) throws IOException {
        RandomAccessFile idx = getIndexFile(indexId);
        if (idx == null) {
            throw new IOException("Index " + indexId + " not found or not loaded.");
        }

        long indexOffset = (long) archiveId * INDEX_ENTRY_SIZE;
        if (indexOffset + INDEX_ENTRY_SIZE > idx.length()) {
            return null;
        }

        byte[] indexEntry = new byte[INDEX_ENTRY_SIZE];
        synchronized (idx) {
            idx.seek(indexOffset);
            idx.readFully(indexEntry);
        }

        int size = ((indexEntry[0] & 0xFF) << 16) | ((indexEntry[1] & 0xFF) << 8) | (indexEntry[2] & 0xFF);
        int sector = ((indexEntry[3] & 0xFF) << 16) | ((indexEntry[4] & 0xFF) << 8) | (indexEntry[5] & 0xFF);

        if (size <= 0 || sector <= 0) return null;

        byte[] data = new byte[size];
        int remaining = size;
        int dataOffset = 0;
        int chunk = 0;

        boolean expanded = archiveId >= 65536;
        int headerSize = expanded ? EXPANDED_HEADER_SIZE : HEADER_SIZE;
        int dataPerSector = expanded ? EXPANDED_DATA_SIZE : DATA_SIZE;

        while (remaining > 0) {
            if (sector == 0) break;

            long sectorOffset = (long) sector * SECTOR_SIZE;
            byte[] sectorData = new byte[SECTOR_SIZE];

            synchronized (dataFile) {
                dataFile.seek(sectorOffset);
                dataFile.readFully(sectorData);
            }

            int sectorArchiveId, sectorChunk, nextSector, sectorIndexId;

            if (expanded) {
                sectorArchiveId = ((sectorData[0] & 0xFF) << 24) | ((sectorData[1] & 0xFF) << 16) | ((sectorData[2] & 0xFF) << 8) | (sectorData[3] & 0xFF);
                sectorChunk = ((sectorData[4] & 0xFF) << 8) | (sectorData[5] & 0xFF);
                nextSector = ((sectorData[6] & 0xFF) << 16) | ((sectorData[7] & 0xFF) << 8) | (sectorData[8] & 0xFF);
                sectorIndexId = sectorData[9] & 0xFF;
            } else {
                sectorArchiveId = ((sectorData[0] & 0xFF) << 8) | (sectorData[1] & 0xFF);
                sectorChunk = ((sectorData[2] & 0xFF) << 8) | (sectorData[3] & 0xFF);
                nextSector = ((sectorData[4] & 0xFF) << 16) | ((sectorData[5] & 0xFF) << 8) | (sectorData[6] & 0xFF);
                sectorIndexId = sectorData[7] & 0xFF;
            }

            if (sectorArchiveId != archiveId || sectorChunk != chunk || sectorIndexId != indexId) {
                throw new IOException("Cache sector corruption at index " + indexId + " archive " + archiveId);
            }

            int toRead = Math.min(remaining, dataPerSector);
            System.arraycopy(sectorData, headerSize, data, dataOffset, toRead);

            remaining -= toRead;
            dataOffset += toRead;
            sector = nextSector;
            chunk++;
        }
        return data;
    }

    public void write(int indexId, int archiveId, byte[] data) throws IOException {
        RandomAccessFile idx = getIndexFile(indexId);
        if (idx == null) throw new IOException("Index " + indexId + " not found");

        boolean expanded = archiveId >= 65536;
        int headerSize = expanded ? EXPANDED_HEADER_SIZE : HEADER_SIZE;
        int dataPerSector = expanded ? EXPANDED_DATA_SIZE : DATA_SIZE;

        int totalSectors = (data.length + dataPerSector - 1) / dataPerSector;
        int startSector;

        synchronized (dataFile) {
            long length = dataFile.length();
            if (length < SECTOR_SIZE) {
                dataFile.setLength(SECTOR_SIZE);
                length = SECTOR_SIZE;
            }
            startSector = (int) (length / SECTOR_SIZE);
            dataFile.setLength(length + (long) totalSectors * SECTOR_SIZE);
        }

        int currentSector = startSector;
        int remaining = data.length;
        int dataOffset = 0;

        for (int chunk = 0; chunk < totalSectors; chunk++) {
            int nextSector = (chunk < totalSectors - 1) ? (currentSector + 1) : 0;
            int toWrite = Math.min(remaining, dataPerSector);
            byte[] sectorData = new byte[SECTOR_SIZE];

            if (expanded) {
                sectorData[0] = (byte) (archiveId >> 24); sectorData[1] = (byte) (archiveId >> 16);
                sectorData[2] = (byte) (archiveId >> 8); sectorData[3] = (byte) archiveId;
                sectorData[4] = (byte) (chunk >> 8); sectorData[5] = (byte) chunk;
                sectorData[6] = (byte) (nextSector >> 16); sectorData[7] = (byte) (nextSector >> 8);
                sectorData[8] = (byte) nextSector; sectorData[9] = (byte) indexId;
            } else {
                sectorData[0] = (byte) (archiveId >> 8); sectorData[1] = (byte) archiveId;
                sectorData[2] = (byte) (chunk >> 8); sectorData[3] = (byte) chunk;
                sectorData[4] = (byte) (nextSector >> 16); sectorData[5] = (byte) (nextSector >> 8);
                sectorData[6] = (byte) nextSector; sectorData[7] = (byte) indexId;
            }

            System.arraycopy(data, dataOffset, sectorData, headerSize, toWrite);
            synchronized (dataFile) {
                dataFile.seek((long) currentSector * SECTOR_SIZE);
                dataFile.write(sectorData);
            }
            remaining -= toWrite;
            dataOffset += toWrite;
            currentSector = nextSector != 0 ? nextSector : currentSector + 1;
        }

        byte[] entry = new byte[INDEX_ENTRY_SIZE];
        entry[0] = (byte) (data.length >> 16); entry[1] = (byte) (data.length >> 8); entry[2] = (byte) data.length;
        entry[3] = (byte) (startSector >> 16); entry[4] = (byte) (startSector >> 8); entry[5] = (byte) startSector;

        long indexOffset = (long) archiveId * INDEX_ENTRY_SIZE;
        synchronized (idx) {
            if (indexOffset + INDEX_ENTRY_SIZE > idx.length()) idx.setLength(indexOffset + INDEX_ENTRY_SIZE);
            idx.seek(indexOffset);
            idx.write(entry);
        }
    }


    /**
     * Encodes (compresses) and writes data as a container to the specified index and archive.
     * * @param indexId The index (e.g., 18 for NPCs)
     * @param archiveId The archive (usually the NPC ID)
     * @param data The raw uncompressed bytes of the NPC definition
     * @param compressionType The type of compression to use (GZIP, BZIP2, or None)
     */
    public int writeCompressed(int indexId, int archiveId, byte[] data, int compressionType) throws IOException {
        // Wrap the raw data in a Container
        Container container = new Container(compressionType, data);

        // Encode the container (this adds the compression header and performs the compression)
        byte[] encodedData = container.encode();

        // Write the compressed result to the cache
        write(indexId, archiveId, encodedData);

        // Return the CRC32 of the encoded data so callers can update the reference table
        CRC32 crc32 = new CRC32();
        crc32.update(encodedData);
        return (int) crc32.getValue();
    }

    public byte[] readDecompressed(int indexId, int archiveId) throws IOException {
        byte[] raw = read(indexId, archiveId);
        if (raw == null) return null;
        return Container.decode(raw).getData();
    }

    public ReferenceTable getReferenceTable(int indexId) throws IOException {
        byte[] raw = read(META_INDEX, indexId);
        if (raw == null) return null;
        return ReferenceTable.decode(Container.decode(raw).getData());
    }

    private RandomAccessFile getIndexFile(int indexId) {
        if (indexId == META_INDEX) return metaIndexFile;
        if (indexId < 0 || indexId >= indexFiles.length) return null;
        return indexFiles[indexId];
    }
}