package com.npceditor.def;

import com.npceditor.cache.Cache;
import com.npceditor.cache.Container;
import com.npceditor.cache.ReferenceTable;

import java.io.IOException;
import java.util.*;

/**
 * Manages loading and saving NPC definitions from/to the cache.
 *
 * 667 cache format: NPCs are stored in multi-file archives in idx18.
 *   archiveId = npcId / 128  (id >>> 7)
 *   fileId    = npcId % 128  (id & 0x7F)
 * Each archive holds up to 128 NPCs as separate files.
 */
public class NPCDefinitionManager {

    private final Cache cache;
    private final Map<Integer, NPCDefinition> definitions = new LinkedHashMap<>();
    private ReferenceTable referenceTable;
    private int compressionType = Container.COMPRESSION_GZIP;
    private int refTableCompressionType = Container.COMPRESSION_GZIP;

    public NPCDefinitionManager(Cache cache) {
        this.cache = cache;
    }

    /**
     * Loads all NPC definitions from the cache.
     */
    public void loadAll() throws IOException {
        definitions.clear();

        // Read the raw container so we can capture its compression type for later writes
        byte[] rtRaw = cache.read(Cache.META_INDEX, Cache.NPC_INDEX);
        if (rtRaw != null) {
            Container rtContainer = Container.decode(rtRaw);
            refTableCompressionType = rtContainer.getCompressionType();
            referenceTable = ReferenceTable.decode(rtContainer.getData());
            loadFromReferenceTable();
        } else {
            loadSequential();
        }
    }

    private void loadFromReferenceTable() throws IOException {
        int[] archiveIds = referenceTable.getArchiveIds();
        int[][] allFileIds = referenceTable.getFileIds();

        for (int i = 0; i < archiveIds.length; i++) {
            int archiveId = archiveIds[i];
            try {
                byte[] raw = cache.read(Cache.NPC_INDEX, archiveId);
                if (raw == null) continue;

                Container container = Container.decode(raw);
                compressionType = container.getCompressionType();
                byte[] data = container.getData();

                // Use loop index i to access fileIds (not archiveId, which is the value)
                int[] fileIds = allFileIds[i];

                if (fileIds.length <= 1) {
                    // Single-file archive: archiveId is the NPC ID
                    NPCDefinition def = NPCDefinition.decode(archiveId, data);
                    definitions.put(def.id, def);
                } else {
                    // Multi-file archive: real NPC ID = archiveId * 128 + fileId (local 0-127)
                    unpackArchive(data, fileIds, archiveId);
                }
            } catch (Exception e) {
                System.err.println("Error loading NPC archive " + archiveId + ": " + e.getMessage());
            }
        }
        System.out.println("Loaded " + definitions.size() + " NPC definitions.");
    }

    /**
     * Unpacks a multi-file archive.
     *
     * Trailer format: delta-encoded sizes per chunk per file (4-byte signed ints).
     * The deltas encode size[i] - size[i-1], so accumulating them gives size[i] directly.
     * fileSizes[file][chunk] = the individual byte size of that file in that chunk.
     * Real NPC ID = archiveBase * 128 + fileIds[file].
     */
    private void unpackArchive(byte[] archiveData, int[] fileIds, int archiveBase) {
        unpackArchive(archiveData, fileIds, archiveBase, false);
    }

    /**
     * Unpacks a multi-file archive into definitions.
     * @param skipExisting if true, won't overwrite NPCs already loaded in definitions
     *                     (used by pre-save recovery to fill gaps without overwriting edits)
     */
    private void unpackArchive(byte[] archiveData, int[] fileIds, int archiveBase, boolean skipExisting) {
        int numFiles = fileIds.length;
        int chunks = archiveData[archiveData.length - 1] & 0xFF;

        int pos = archiveData.length - 1 - (numFiles * chunks * 4);
        if (pos < 0) {
            throw new IllegalStateException("corrupted archive data: " + archiveData.length +
                    "b for " + numFiles + " files, " + chunks + " chunks");
        }
        int[][] fileSizes = new int[numFiles][chunks];

        for (int chunk = 0; chunk < chunks; chunk++) {
            int accumulator = 0;
            for (int file = 0; file < numFiles; file++) {
                int delta = ((archiveData[pos++] & 0xFF) << 24) |
                        ((archiveData[pos++] & 0xFF) << 16) |
                        ((archiveData[pos++] & 0xFF) << 8) |
                        (archiveData[pos++] & 0xFF);
                accumulator += delta;
                fileSizes[file][chunk] = accumulator;
            }
        }

        int dataReadPos = 0;
        for (int file = 0; file < numFiles; file++) {
            int totalFileSize = 0;
            for (int chunk = 0; chunk < chunks; chunk++) {
                totalFileSize += fileSizes[file][chunk];
            }

            byte[] fileData = new byte[totalFileSize];
            int fileWritePos = 0;
            for (int chunk = 0; chunk < chunks; chunk++) {
                int chunkSize = fileSizes[file][chunk];
                System.arraycopy(archiveData, dataReadPos, fileData, fileWritePos, chunkSize);
                dataReadPos += chunkSize;
                fileWritePos += chunkSize;
            }

            try {
                int npcId = archiveBase * 128 + fileIds[file];
                if (!skipExisting || !definitions.containsKey(npcId)) {
                    NPCDefinition def = NPCDefinition.decode(npcId, fileData);
                    definitions.put(def.id, def);
                }
            } catch (Exception e) {
                System.err.println("Error decoding NPC in archive " + archiveBase + " file " + fileIds[file] + ": " + e.getMessage());
            }
        }
    }

    /**
     * Before saving an archive, try to recover any NPCs that exist on disk but
     * weren't loaded into memory (e.g. because the initial load threw an error for
     * that archive). Fills gaps in definitions without overwriting already-loaded NPCs.
     */
    private void recoverArchiveIfNeeded(int archiveId) {
        if (referenceTable == null) return;
        int[] archiveIds = referenceTable.getArchiveIds();
        int[][] allFileIds = referenceTable.getFileIds();
        int baseNpcId = archiveId * 128;

        for (int i = 0; i < archiveIds.length; i++) {
            if (archiveIds[i] != archiveId) continue;

            int[] existingFileIds = allFileIds[i];
            boolean anyMissing = false;
            for (int fid : existingFileIds) {
                if (!definitions.containsKey(baseNpcId + fid)) { anyMissing = true; break; }
            }
            if (!anyMissing) return;

            try {
                byte[] raw = cache.read(Cache.NPC_INDEX, archiveId);
                if (raw == null) return;
                byte[] data = Container.decode(raw).getData();
                unpackArchive(data, existingFileIds, archiveId, true);
            } catch (Exception e) {
                System.err.println("Pre-save recovery failed for archive " + archiveId + ": " + e.getMessage());
            }
            return;
        }
    }

    private void loadSequential() throws IOException {
        int entryCount = cache.getEntryCount(Cache.NPC_INDEX);
        for (int i = 0; i < entryCount; i++) {
            try {
                byte[] raw = cache.read(Cache.NPC_INDEX, i);
                if (raw == null) continue;
                byte[] data = Container.decode(raw).getData();
                NPCDefinition def = NPCDefinition.decode(i, data);
                definitions.put(def.id, def);
            } catch (Exception ignored) {}
        }
    }

    /**
     * Saves an NPC definition back to the cache.
     *
     * For the 667 multi-file format, we rebuild the entire archive containing
     * this NPC (archiveId = npcId / 128) with all NPCs in that range.
     */
    public void save(NPCDefinition def) throws IOException {
        definitions.put(def.id, def.copy());

        int archiveId = def.id / 128;
        int baseNpcId = archiveId * 128;

        // If some NPCs in this archive failed to load initially, try to recover them
        // from disk so we don't overwrite them with an incomplete archive.
        recoverArchiveIfNeeded(archiveId);

        // Collect all present NPCs in this archive slot (IDs baseNpcId..baseNpcId+127)
        List<Integer> fileIdList = new ArrayList<>();
        List<byte[]> fileDataList = new ArrayList<>();
        for (int fileId = 0; fileId < 128; fileId++) {
            NPCDefinition npc = definitions.get(baseNpcId + fileId);
            if (npc != null) {
                fileIdList.add(fileId);
                fileDataList.add(npc.encode());
            }
        }

        byte[] packed = packArchive(fileDataList.toArray(new byte[0][]));
        int archiveCrc = cache.writeCompressed(Cache.NPC_INDEX, archiveId, packed, compressionType);

        // Keep the reference table in sync so future loads pick up the change
        if (referenceTable != null) {
            int[] fileIdArray = fileIdList.stream().mapToInt(Integer::intValue).toArray();
            referenceTable.updateArchive(archiveId, fileIdArray, archiveCrc);
            byte[] rtData = referenceTable.encode();
            cache.writeCompressed(Cache.META_INDEX, Cache.NPC_INDEX, rtData, refTableCompressionType);
        }
    }

    /**
     * Packs multiple NPC data blobs into a single multi-file archive.
     * Uses 1 chunk. Trailer stores individual file sizes as 4-byte ints,
     * followed by chunk count (1 byte = 0x01).
     */
    private byte[] packArchive(byte[][] files) {
        int totalData = 0;
        for (byte[] f : files) totalData += f.length;

        // data + trailer (4 bytes per file) + 1 byte chunk count
        byte[] result = new byte[totalData + files.length * 4 + 1];
        int pos = 0;

        for (byte[] f : files) {
            System.arraycopy(f, 0, result, pos, f.length);
            pos += f.length;
        }

        // Trailer: delta-encoded sizes (size[i] - size[i-1]) as 4-byte signed ints
        int prevSize = 0;
        for (byte[] f : files) {
            int delta = f.length - prevSize;
            result[pos++] = (byte) (delta >> 24);
            result[pos++] = (byte) (delta >> 16);
            result[pos++] = (byte) (delta >> 8);
            result[pos++] = (byte) delta;
            prevSize = f.length;
        }

        result[pos] = 1; // 1 chunk
        return result;
    }

    /**
     * Deletes an NPC definition from memory and rewrites its archive in the cache.
     */
    public void delete(int id) throws IOException {
        if (!definitions.containsKey(id)) return;

        int archiveId = id / 128;
        int baseNpcId = archiveId * 128;

        // Recover BEFORE removing — recoverArchiveIfNeeded checks for NPCs missing from
        // definitions. If we remove first, it sees the deleted NPC as "missing" and re-loads
        // it from disk, undoing the deletion in memory.
        recoverArchiveIfNeeded(archiveId);
        definitions.remove(id);

        List<Integer> fileIdList = new ArrayList<>();
        List<byte[]> fileDataList = new ArrayList<>();
        for (int fileId = 0; fileId < 128; fileId++) {
            NPCDefinition npc = definitions.get(baseNpcId + fileId);
            if (npc != null) {
                fileIdList.add(fileId);
                fileDataList.add(npc.encode());
            }
        }

        byte[] packed = packArchive(fileDataList.toArray(new byte[0][]));
        int archiveCrc = cache.writeCompressed(Cache.NPC_INDEX, archiveId, packed, compressionType);

        if (referenceTable != null) {
            int[] fileIdArray = fileIdList.stream().mapToInt(Integer::intValue).toArray();
            referenceTable.updateArchive(archiveId, fileIdArray, archiveCrc);
            byte[] rtData = referenceTable.encode();
            cache.writeCompressed(Cache.META_INDEX, Cache.NPC_INDEX, rtData, refTableCompressionType);
        }
    }

    public NPCDefinition get(int id) {
        return definitions.get(id);
    }

    public List<NPCDefinition> getSorted() {
        List<NPCDefinition> sorted = new ArrayList<>(definitions.values());
        sorted.sort(Comparator.comparingInt(d -> d.id));
        return sorted;
    }

    public List<NPCDefinition> search(String query) {
        if (query == null || query.isEmpty()) return getSorted();

        String lowerQuery = query.toLowerCase().trim();
        List<NPCDefinition> results = new ArrayList<>();

        try {
            int id = Integer.parseInt(lowerQuery);
            if (definitions.containsKey(id)) results.add(definitions.get(id));
        } catch (NumberFormatException ignored) {}

        for (NPCDefinition def : definitions.values()) {
            if (def.name != null && def.name.toLowerCase().contains(lowerQuery)) {
                if (!results.contains(def)) results.add(def);
            }
        }
        results.sort(Comparator.comparingInt(d -> d.id));
        return results;
    }

    public int getCount() {
        return definitions.size();
    }
}
