package com.npceditor.cache;

import java.io.IOException;

/**
 * Parses the RS2 reference table (from index 255) which contains
 * metadata about each archive in a cache index.
 *
 * The reference table tells us:
 * - How many archives/groups exist in an index
 * - How many files exist within each archive
 * - Archive IDs, file IDs, name hashes, CRCs, versions
 *
 * Field order (matching Alex store's encodeHeader/decodeHeader):
 *   format, version, flags, archiveCount, archiveIDs,
 *   nameHashes (if named), WHIRLPOOL (if usesWhirlpool), CRCs,
 *   versions, fileCounts, fileIDs, fileNameHashes (if named)
 */
public class ReferenceTable {

    private int format;
    private int version;
    private int flags;
    private int[] archiveIds;
    private int[] archiveNameHashes;
    private int[] archiveCrcs;
    private int[] archiveVersions;
    private byte[][] archiveWhirlpools;
    private int[][] fileIds;
    private int[][] fileNameHashes;

    public int getFormat() { return format; }
    public int getArchiveCount() { return archiveIds == null ? 0 : archiveIds.length; }
    public int[] getArchiveIds() { return archiveIds; }
    public int getHighestArchiveId() {
        if (archiveIds == null || archiveIds.length == 0) return -1;
        return archiveIds[archiveIds.length - 1];
    }
    public int[][] getFileIds() { return fileIds; }

    public int getFileCount(int archiveIndex) {
        if (fileIds == null || archiveIndex >= fileIds.length) return 0;
        return fileIds[archiveIndex] == null ? 0 : fileIds[archiveIndex].length;
    }

    /**
     * Decodes a reference table from its binary data.
     *
     * Field order matches the Alex store:
     *   nameHashes → whirlpool → CRCs → versions
     */
    public static ReferenceTable decode(byte[] data) throws IOException {
        ReferenceTable table = new ReferenceTable();
        RSInputStream stream = new RSInputStream(data);

        table.format = stream.readUnsignedByte();
        if (table.format >= 6) {
            table.version = stream.readInt();
        }
        table.flags = stream.readUnsignedByte();

        boolean hasNames     = (table.flags & 0x1) != 0;
        boolean hasWhirlpool = (table.flags & 0x2) != 0;

        // Read number of archives
        int archiveCount;
        if (table.format >= 7) {
            archiveCount = stream.readBigSmart();
        } else {
            archiveCount = stream.readUnsignedShort();
        }

        // Read archive IDs (delta-encoded)
        table.archiveIds = new int[archiveCount];
        int accumulator = 0;
        for (int i = 0; i < archiveCount; i++) {
            int delta;
            if (table.format >= 7) {
                delta = stream.readBigSmart();
            } else {
                delta = stream.readUnsignedShort();
            }
            accumulator += delta;
            table.archiveIds[i] = accumulator;
        }

        // Read archive name hashes
        if (hasNames) {
            table.archiveNameHashes = new int[archiveCount];
            for (int i = 0; i < archiveCount; i++) {
                table.archiveNameHashes[i] = stream.readInt();
            }
        }

        // Read whirlpool hashes FIRST (before CRCs) — matches Alex store decodeHeader
        if (hasWhirlpool) {
            table.archiveWhirlpools = new byte[archiveCount][64];
            for (int i = 0; i < archiveCount; i++) {
                table.archiveWhirlpools[i] = stream.readBytes(64);
            }
        }

        // Read CRCs SECOND (after whirlpool) — matches Alex store decodeHeader
        table.archiveCrcs = new int[archiveCount];
        for (int i = 0; i < archiveCount; i++) {
            table.archiveCrcs[i] = stream.readInt();
        }

        // Read versions
        table.archiveVersions = new int[archiveCount];
        for (int i = 0; i < archiveCount; i++) {
            table.archiveVersions[i] = stream.readInt();
        }

        // Read file counts per archive
        int[] fileCounts = new int[archiveCount];
        for (int i = 0; i < archiveCount; i++) {
            if (table.format >= 7) {
                fileCounts[i] = stream.readBigSmart();
            } else {
                fileCounts[i] = stream.readUnsignedShort();
            }
        }

        // Read file IDs (delta-encoded within each archive)
        table.fileIds = new int[archiveCount][];
        for (int i = 0; i < archiveCount; i++) {
            table.fileIds[i] = new int[fileCounts[i]];
            accumulator = 0;
            for (int j = 0; j < fileCounts[i]; j++) {
                int delta;
                if (table.format >= 7) {
                    delta = stream.readBigSmart();
                } else {
                    delta = stream.readUnsignedShort();
                }
                accumulator += delta;
                table.fileIds[i][j] = accumulator;
            }
        }

        // Read file name hashes
        if (hasNames) {
            table.fileNameHashes = new int[archiveCount][];
            for (int i = 0; i < archiveCount; i++) {
                table.fileNameHashes[i] = new int[fileCounts[i]];
                for (int j = 0; j < fileCounts[i]; j++) {
                    table.fileNameHashes[i][j] = stream.readInt();
                }
            }
        }

        return table;
    }

    /**
     * Updates the file list for an existing archive, or inserts a new archive entry
     * in sorted order if it doesn't exist yet.
     *
     * FIX: archiveNameHashes and fileNameHashes are now properly resized when a
     * brand-new archive is inserted. Previously these arrays were left at length n
     * while all other arrays grew to n+1, causing encode() to write a misaligned
     * binary to idx255 — which made the server send wrong CRCs to the client,
     * causing the "Loading - please wait" black screen on every restart.
     */
    public void updateArchive(int archiveId, int[] newFileIds, int crc) {
        // Find existing entry — update in place
        for (int i = 0; i < archiveIds.length; i++) {
            if (archiveIds[i] == archiveId) {
                fileIds[i] = newFileIds;
                if (archiveCrcs != null) archiveCrcs[i] = crc;
                if (archiveVersions != null) archiveVersions[i]++;
                // Zero the whirlpool for this archive since the data changed
                if (archiveWhirlpools != null && i < archiveWhirlpools.length) {
                    archiveWhirlpools[i] = new byte[64];
                }
                // Zero file name hashes for this archive since files changed
                if (fileNameHashes != null && i < fileNameHashes.length) {
                    fileNameHashes[i] = new int[newFileIds.length];
                }
                version++;
                return;
            }
        }

        // ── Insert new archive in sorted order ────────────────────────────────

        int insertAt = archiveIds.length;
        for (int i = 0; i < archiveIds.length; i++) {
            if (archiveIds[i] > archiveId) { insertAt = i; break; }
        }

        int n = archiveIds.length;

        // Allocate all resized arrays — including the two that were previously missing
        int[]    newIds          = new int[n + 1];
        int[]    newCrcs         = new int[n + 1];
        int[]    newVers         = new int[n + 1];
        int[][]  newFiles        = new int[n + 1][];
        byte[][] newWps          = archiveWhirlpools  != null ? new byte[n + 1][64] : null;
        int[]    newNameHashes   = archiveNameHashes  != null ? new int[n + 1]      : null; // FIX
        int[][]  newFileNameHash = fileNameHashes     != null ? new int[n + 1][]    : null; // FIX

        // Copy entries before insertion point
        System.arraycopy(archiveIds,                                             0, newIds,   0, insertAt);
        System.arraycopy(archiveCrcs     != null ? archiveCrcs     : new int[n], 0, newCrcs,  0, insertAt);
        System.arraycopy(archiveVersions != null ? archiveVersions : new int[n], 0, newVers,  0, insertAt);
        System.arraycopy(fileIds,                                                0, newFiles, 0, insertAt);
        if (newWps          != null) System.arraycopy(archiveWhirlpools, 0, newWps,          0, insertAt); // FIX
        if (newNameHashes   != null) System.arraycopy(archiveNameHashes, 0, newNameHashes,   0, insertAt); // FIX
        if (newFileNameHash != null) System.arraycopy(fileNameHashes,    0, newFileNameHash, 0, insertAt); // FIX

        // Set the new entry
        newIds[insertAt]   = archiveId;
        newCrcs[insertAt]  = crc;
        newVers[insertAt]  = 1;
        newFiles[insertAt] = newFileIds;
        // newWps[insertAt]          is already new byte[64] (zeros) — fine
        // newNameHashes[insertAt]   is already 0                    — fine (no name for new archive)
        // newFileNameHash[insertAt] is already null                 — fine

        // Copy entries after insertion point
        System.arraycopy(archiveIds,                                               insertAt, newIds,          insertAt + 1, n - insertAt);
        System.arraycopy(archiveCrcs     != null ? archiveCrcs     : new int[n],  insertAt, newCrcs,         insertAt + 1, n - insertAt);
        System.arraycopy(archiveVersions != null ? archiveVersions : new int[n],  insertAt, newVers,         insertAt + 1, n - insertAt);
        System.arraycopy(fileIds,                                                  insertAt, newFiles,        insertAt + 1, n - insertAt);
        if (newWps          != null) System.arraycopy(archiveWhirlpools, insertAt, newWps,          insertAt + 1, n - insertAt); // FIX
        if (newNameHashes   != null) System.arraycopy(archiveNameHashes, insertAt, newNameHashes,   insertAt + 1, n - insertAt); // FIX
        if (newFileNameHash != null) System.arraycopy(fileNameHashes,    insertAt, newFileNameHash, insertAt + 1, n - insertAt); // FIX

        // Assign all updated arrays back
        archiveIds        = newIds;
        archiveCrcs       = newCrcs;
        archiveVersions   = newVers;
        fileIds           = newFiles;
        archiveWhirlpools = newWps;
        archiveNameHashes = newNameHashes; // FIX
        fileNameHashes    = newFileNameHash; // FIX
        version++;
    }

    /**
     * Encodes the reference table back to binary so it can be written to idx255.
     * Supports format 6 and 7.
     *
     * Field order matches the Alex store encodeHeader:
     *   nameHashes → whirlpool → CRCs → versions
     */
    public byte[] encode() {
        RSOutputStream out = new RSOutputStream();
        out.writeByte(format);
        if (format >= 6) out.writeInt(version);
        out.writeByte(flags);

        boolean hasNames     = (flags & 0x1) != 0;
        boolean hasWhirlpool = (flags & 0x2) != 0;

        int count = archiveIds.length;
        if (format >= 7) out.writeBigSmart(count);
        else             out.writeShort(count);

        // Archive IDs — delta encoded
        int prev = 0;
        for (int id : archiveIds) {
            if (format >= 7) out.writeBigSmart(id - prev);
            else             out.writeShort(id - prev);
            prev = id;
        }

        // Archive name hashes
        if (hasNames && archiveNameHashes != null) {
            for (int h : archiveNameHashes) out.writeInt(h);
        }

        // Whirlpool FIRST (before CRCs) — matches Alex store encodeHeader
        if (hasWhirlpool) {
            for (int i = 0; i < count; i++) {
                if (archiveWhirlpools != null && i < archiveWhirlpools.length && archiveWhirlpools[i] != null) {
                    out.writeBytes(archiveWhirlpools[i]);
                } else {
                    for (int j = 0; j < 64; j++) out.writeByte(0);
                }
            }
        }

        // CRCs SECOND (after whirlpool) — matches Alex store encodeHeader
        for (int i = 0; i < count; i++) {
            out.writeInt(archiveCrcs != null ? archiveCrcs[i] : 0);
        }

        // Versions
        for (int i = 0; i < count; i++) {
            out.writeInt(archiveVersions != null ? archiveVersions[i] : 0);
        }

        // File counts
        for (int[] files : fileIds) {
            if (format >= 7) out.writeBigSmart(files.length);
            else             out.writeShort(files.length);
        }

        // File IDs — delta encoded within each archive
        for (int[] files : fileIds) {
            int prevId = 0;
            for (int fid : files) {
                if (format >= 7) out.writeBigSmart(fid - prevId);
                else             out.writeShort(fid - prevId);
                prevId = fid;
            }
        }

        // File name hashes
        if (hasNames && fileNameHashes != null) {
            for (int[] hashes : fileNameHashes) {
                if (hashes != null) {
                    for (int h : hashes) out.writeInt(h);
                }
            }
        }

        return out.toByteArray();
    }
}