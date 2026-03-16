package com.npceditor.def;

import com.npceditor.cache.RSInputStream;
import com.npceditor.cache.RSOutputStream;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents a single NPC definition from a RuneScape 667 cache.
 * All opcodes and fields match the server's NPCDefinitions class.
 */
public class NPCDefinition {

    // ── Identity ──
    public int id = -1;
    public String name = "null";
    public int combatLevel = -1;
    public int size = 1;

    // ── Models ──
    public int[] modelIds;
    public int[] anIntArray892; // chat head models (opcode 60)
    public int[][] anIntArrayArray840; // model offsets (opcode 121)

    // ── Render ──
    public int renderEmote = -1;     // opcode 127
    public int anInt853 = 32;        // opcode 103

    // ── Scaling ──
    public int anInt864 = 128;       // opcode 97 (width scale)
    public int anInt899 = 128;       // opcode 98 (height scale)

    // ── Colors / Textures ──
    public short[] aShortArray896;   // original colors
    public short[] aShortArray859;   // modified colors
    public short[] aShortArray880;   // original textures
    public short[] aShortArray866;   // modified textures
    public byte[] aByteArray861;     // recolor palette

    // ── Options ──
    public String[] options = new String[5];

    // ── Map / Visibility ──
    public boolean isVisibleOnMap = true;   // opcode 93 sets false
    public int headIcons = -1;              // opcode 102
    public boolean aBoolean841 = true;      // opcode 107 sets false (clickable)
    public boolean aBoolean3190 = false;    // opcode 162 (invisible)

    // ── Lighting ──
    public int anInt869 = 0;         // ambient
    public int anInt897 = 0;         // contrast * 5

    // ── Booleans ──
    public boolean aBoolean863 = false;  // opcode 99 (render priority)
    public boolean aBoolean852 = true;   // opcode 109 sets false
    public boolean aBoolean857 = true;   // opcode 111 sets false
    public boolean aBoolean849 = false;  // opcode 141
    public boolean aBoolean856 = false;  // opcode 143

    // ── Walk ──
    public byte walkMask = (byte) 0;
    public byte respawnDirection = (byte) 7;

    // ── Morphing / Transforms ──
    public int anInt844 = -1;        // varBit
    public int anInt888 = -1;        // settingId
    public int[] anIntArray845;      // morphism IDs
    public boolean usedOpcode118 = false;

    // ── Sound ──
    public int anInt876 = -1;
    public int anInt842 = -1;
    public int anInt884 = -1;
    public int anInt871 = -1;
    public int anInt875 = 0;

    // ── Opcodes 135-142 ──
    public int anInt833 = -1;
    public int anInt874 = -1;
    public int anInt837 = -1;
    public int anInt889 = -1;
    public short aShort862 = (short) 0;
    public short aShort894 = (short) 0;
    public byte aByte851 = (byte) -96;
    public byte aByte854 = (byte) -16;
    public int opcode115a = -1;
    public int opcode115b = -1;
    public int anInt836 = -1;
    public int anInt846 = -1;
    public int anInt901 = -1;
    public int anInt872 = -1;
    public int anInt879 = -1;
    public int anInt850 = 255;
    public int anInt870 = -1;

    // ── Opcode 155 ──
    public int aByte821 = 0;
    public int aByte824 = 0;
    public int aByte843 = 0;
    public int aByte855 = 0;

    public boolean hasOpcode158 = false;
    public boolean hasOpcode159 = false;
    public int[] anIntArray885;
    public int opcode163Value = -1;
    public int opcode164a = -1;
    public int opcode164b = -1;
    public int opcode165Value = -1;
    public int opcode168Value = -1;
    public int opcode128Value = -1;

    public HashMap<Integer, Object> aClass180_832;

    public static NPCDefinition createEmpty(int id) {
        NPCDefinition def = new NPCDefinition();
        def.id = id;
        def.name = "null";
        return def;
    }

    public static NPCDefinition decode(int id, byte[] data) {
        NPCDefinition def = new NPCDefinition();
        def.id = id;
        if (data == null || data.length == 0) return def;
        RSInputStream stream = new RSInputStream(data);
        while (stream.remaining() > 0) {
            int opcode = stream.readUnsignedByte();
            if (opcode == 0) break;
            def.decodeOpcode(stream, opcode);
        }
        return def;
    }

    private void decodeOpcode(RSInputStream stream, int opcode) {
        switch (opcode) {
            case 1:
                int count = stream.readUnsignedByte();
                modelIds = new int[count];
                for (int i = 0; i < count; i++) {
                    modelIds[i] = stream.readBigSmart();
                    if (modelIds[i] == 65535) modelIds[i] = -1;
                }
                break;
            case 2: name = stream.readString(); break;
            case 12: size = stream.readUnsignedByte(); break;
            case 30: case 31: case 32: case 33: case 34:
                options[opcode - 30] = stream.readString();
                if (options[opcode - 30].equalsIgnoreCase("Hidden")) options[opcode - 30] = null;
                break;
            case 40:
                int c40 = stream.readUnsignedByte();
                aShortArray896 = new short[c40];
                aShortArray859 = new short[c40];
                for (int i = 0; i < c40; i++) {
                    aShortArray896[i] = (short) stream.readUnsignedShort();
                    aShortArray859[i] = (short) stream.readUnsignedShort();
                }
                break;
            case 41:
                int c41 = stream.readUnsignedByte();
                aShortArray880 = new short[c41];
                aShortArray866 = new short[c41];
                for (int i = 0; i < c41; i++) {
                    aShortArray880[i] = (short) stream.readUnsignedShort();
                    aShortArray866[i] = (short) stream.readUnsignedShort();
                }
                break;
            case 42:
                int c42 = stream.readUnsignedByte();
                aByteArray861 = new byte[c42];
                for (int i = 0; i < c42; i++) aByteArray861[i] = (byte) stream.readByte();
                break;
            case 60:
                // Chat head models — server ignores bytes for this opcode in 667.
                // Read count + N bigSmarts to stay in sync with cache data.
                int c60 = stream.readUnsignedByte();
                anIntArray892 = new int[c60];
                for (int i = 0; i < c60; i++) anIntArray892[i] = stream.readBigSmart();
                break;
            case 93: isVisibleOnMap = false; break;
            case 95: combatLevel = stream.readUnsignedShort(); break;
            case 97: anInt864 = stream.readUnsignedShort(); break;
            case 98: anInt899 = stream.readUnsignedShort(); break;
            case 99: aBoolean863 = true; break;
            case 100: anInt869 = stream.readByte(); break;
            case 101: anInt897 = stream.readByte() * 5; break;
            case 102: headIcons = stream.readUnsignedShort(); break;
            case 103: anInt853 = stream.readUnsignedShort(); break;
            case 106:
                anInt844 = stream.readUnsignedShort();
                if (anInt844 == 65535) anInt844 = -1;
                anInt888 = stream.readUnsignedShort();
                if (anInt888 == 65535) anInt888 = -1;
                int c106 = stream.readUnsignedByte();
                anIntArray845 = new int[c106 + 2];
                for (int i = 0; i <= c106; i++) {
                    anIntArray845[i] = stream.readUnsignedShort();
                    if (anIntArray845[i] == 65535) anIntArray845[i] = -1;
                }
                anIntArray845[c106 + 1] = -1;
                usedOpcode118 = false;
                break;
            case 107: aBoolean841 = false; break;
            case 109: aBoolean852 = false; break;
            case 111: aBoolean857 = false; break;
            case 113:
                aShort862 = (short) stream.readUnsignedShort();
                aShort894 = (short) stream.readUnsignedShort();
                break;
            case 114:
                aByte851 = (byte) stream.readByte();
                aByte854 = (byte) stream.readByte();
                break;
            case 115:
                opcode115a = stream.readUnsignedByte();
                opcode115b = stream.readUnsignedByte();
                break;
            case 118:
                anInt844 = stream.readUnsignedShort();
                if (anInt844 == 65535) anInt844 = -1;
                anInt888 = stream.readUnsignedShort();
                if (anInt888 == 65535) anInt888 = -1;
                int defM = stream.readUnsignedShort();
                if (defM == 65535) defM = -1;
                int c118 = stream.readUnsignedByte();
                anIntArray845 = new int[c118 + 2];
                for (int i = 0; i <= c118; i++) {
                    anIntArray845[i] = stream.readUnsignedShort();
                    if (anIntArray845[i] == 65535) anIntArray845[i] = -1;
                }
                anIntArray845[c118 + 1] = defM;
                usedOpcode118 = true;
                break;
            case 119: walkMask = (byte) stream.readByte(); break;
            case 121:
                anIntArrayArray840 = new int[modelIds == null ? 0 : modelIds.length][];
                int c121 = stream.readUnsignedByte();
                for (int i = 0; i < c121; i++) {
                    int idx = stream.readUnsignedByte();
                    int[] off = {stream.readByte(), stream.readByte(), stream.readByte()};
                    if (idx < anIntArrayArray840.length) anIntArrayArray840[idx] = off;
                }
                break;
            case 122: anInt836 = stream.readBigSmart(); break;
            case 123: anInt846 = stream.readUnsignedShort(); break;
            case 125: respawnDirection = (byte) stream.readByte(); break;
            case 127: renderEmote = stream.readUnsignedShort(); break;
            case 128: opcode128Value = stream.readUnsignedByte(); break;
            case 134:
                anInt876 = stream.readUnsignedShort();
                anInt842 = stream.readUnsignedShort();
                anInt884 = stream.readUnsignedShort();
                anInt871 = stream.readUnsignedShort();
                anInt875 = stream.readUnsignedByte();
                break;
            case 135:
                anInt833 = stream.readUnsignedByte();
                anInt874 = stream.readUnsignedShort();
                break;
            case 136:
                anInt837 = stream.readUnsignedByte();
                anInt889 = stream.readUnsignedShort();
                break;
            case 137: anInt872 = stream.readUnsignedShort(); break;
            case 138: anInt901 = stream.readBigSmart(); break;
            case 139: anInt879 = stream.readBigSmart(); break;
            case 140: anInt850 = stream.readUnsignedByte(); break;
            case 141: aBoolean849 = true; break;
            case 142: anInt870 = stream.readUnsignedShort(); break;
            case 143: aBoolean856 = true; break;
            case 150: case 151: case 152: case 153: case 154:
                options[opcode - 150] = stream.readString();
                break;
            case 155:
                aByte821 = stream.readByte();
                aByte824 = stream.readByte();
                aByte843 = stream.readByte();
                aByte855 = stream.readByte();
                break;
            case 158: hasOpcode158 = true; break;
            case 159: hasOpcode159 = true; break; // Fixed: was incorrectly set to false
            case 160:
                int c160 = stream.readUnsignedByte();
                anIntArray885 = new int[c160];
                for (int i = 0; i < c160; i++) anIntArray885[i] = stream.readBigSmart();
                break;
            case 162: aBoolean3190 = true; break;
            case 163: opcode163Value = stream.readUnsignedByte(); break;
            case 164:
                opcode164a = stream.readUnsignedShort();
                opcode164b = stream.readUnsignedShort();
                break;
            case 165: opcode165Value = stream.readUnsignedByte(); break;
            case 168: opcode168Value = stream.readUnsignedByte(); break;
            case 249:
                int c249 = stream.readUnsignedByte();
                if (aClass180_832 == null) aClass180_832 = new HashMap<>(c249);
                for (int i = 0; i < c249; i++) {
                    boolean isStr = stream.readUnsignedByte() == 1;
                    int key = stream.readMedium();
                    aClass180_832.put(key, isStr ? stream.readString() : stream.readInt());
                }
                break;
            default:
                // Unknown opcode — log and stop parsing to avoid stream desync
                System.err.println("  Unknown NPC opcode " + opcode + " at stream pos " + stream.getPosition());
                return;
        }
    }

    public byte[] encode() {
        RSOutputStream out = new RSOutputStream(2048);

        // 1: model IDs
        if (modelIds != null && modelIds.length > 0) {
            out.writeByte(1);
            out.writeByte(modelIds.length);
            for (int m : modelIds) out.writeBigSmart(m == -1 ? 65535 : m);
        }
        // 2: name
        if (name != null && !name.equals("null")) { out.writeByte(2); out.writeString(name); }
        // 12: size
        if (size != 1) { out.writeByte(12); out.writeByte(size); }
        // 30-34: right-click options
        for (int i = 0; i < 5; i++) {
            if (options[i] != null) { out.writeByte(30 + i); out.writeString(options[i]); }
        }
        // 40: colors
        if (aShortArray896 != null && aShortArray859 != null) {
            out.writeByte(40);
            out.writeByte(aShortArray896.length);
            for (int i = 0; i < aShortArray896.length; i++) {
                out.writeShort(aShortArray896[i] & 0xFFFF);
                out.writeShort(aShortArray859[i] & 0xFFFF);
            }
        }
        // 41: textures
        if (aShortArray880 != null && aShortArray866 != null) {
            out.writeByte(41);
            out.writeByte(aShortArray880.length);
            for (int i = 0; i < aShortArray880.length; i++) {
                out.writeShort(aShortArray880[i] & 0xFFFF);
                out.writeShort(aShortArray866[i] & 0xFFFF);
            }
        }
        // 42: recolor palette
        if (aByteArray861 != null) {
            out.writeByte(42);
            out.writeByte(aByteArray861.length);
            for (byte b : aByteArray861) out.writeByte(b);
        }
        // 60: chat head models
        if (anIntArray892 != null && anIntArray892.length > 0) {
            out.writeByte(60);
            out.writeByte(anIntArray892.length);
            for (int m : anIntArray892) out.writeBigSmart(m);
        }
        // 93: hidden on minimap
        if (!isVisibleOnMap) out.writeByte(93);
        // 95: combat level
        if (combatLevel != -1) { out.writeByte(95); out.writeShort(combatLevel); }
        // 97: width scale
        if (anInt864 != 128) { out.writeByte(97); out.writeShort(anInt864); }
        // 98: height scale
        if (anInt899 != 128) { out.writeByte(98); out.writeShort(anInt899); }
        // 99: render priority
        if (aBoolean863) out.writeByte(99);
        // 100: ambient
        if (anInt869 != 0) { out.writeByte(100); out.writeByte(anInt869); }
        // 101: contrast
        if (anInt897 != 0) { out.writeByte(101); out.writeByte(anInt897 / 5); }
        // 102: head icons
        if (headIcons != -1) { out.writeByte(102); out.writeShort(headIcons); }
        // 103: anInt853
        if (anInt853 != 32) { out.writeByte(103); out.writeShort(anInt853); }
        // 106 / 118: morphism
        if (anIntArray845 != null && anIntArray845.length >= 2 && anInt844 != -1) {
            int count = anIntArray845.length - 2;
            if (usedOpcode118) {
                out.writeByte(118);
                out.writeShort(anInt844 == -1 ? 65535 : anInt844);
                out.writeShort(anInt888 == -1 ? 65535 : anInt888);
                int defMorph = anIntArray845[count + 1];
                out.writeShort(defMorph == -1 ? 65535 : defMorph);
                out.writeByte(count);
                for (int i = 0; i <= count; i++)
                    out.writeShort(anIntArray845[i] == -1 ? 65535 : anIntArray845[i]);
            } else {
                out.writeByte(106);
                out.writeShort(anInt844 == -1 ? 65535 : anInt844);
                out.writeShort(anInt888 == -1 ? 65535 : anInt888);
                out.writeByte(count);
                for (int i = 0; i <= count; i++)
                    out.writeShort(anIntArray845[i] == -1 ? 65535 : anIntArray845[i]);
            }
        }
        // 107: not clickable
        if (!aBoolean841) out.writeByte(107);
        // 109: aBoolean852
        if (!aBoolean852) out.writeByte(109);
        // 111: aBoolean857
        if (!aBoolean857) out.writeByte(111);
        // 113: aShort862 / aShort894
        if (aShort862 != 0 || aShort894 != 0) {
            out.writeByte(113);
            out.writeShort(aShort862 & 0xFFFF);
            out.writeShort(aShort894 & 0xFFFF);
        }
        // 114: aByte851 / aByte854
        if (aByte851 != (byte) -96 || aByte854 != (byte) -16) {
            out.writeByte(114);
            out.writeByte(aByte851);
            out.writeByte(aByte854);
        }
        // 115: opcode115a / opcode115b
        if (opcode115a != -1 && opcode115b != -1) {
            out.writeByte(115);
            out.writeByte(opcode115a);
            out.writeByte(opcode115b);
        }
        // 119: walk mask
        if (walkMask != 0) { out.writeByte(119); out.writeByte(walkMask); }
        // 121: model offsets
        if (anIntArrayArray840 != null) {
            int count = 0;
            for (int[] off : anIntArrayArray840) { if (off != null) count++; }
            if (count > 0) {
                out.writeByte(121);
                out.writeByte(count);
                for (int i = 0; i < anIntArrayArray840.length; i++) {
                    if (anIntArrayArray840[i] != null) {
                        out.writeByte(i);
                        out.writeByte(anIntArrayArray840[i][0]);
                        out.writeByte(anIntArrayArray840[i][1]);
                        out.writeByte(anIntArrayArray840[i][2]);
                    }
                }
            }
        }
        // 122: anInt836
        if (anInt836 != -1) { out.writeByte(122); out.writeBigSmart(anInt836); }
        // 123: anInt846
        if (anInt846 != -1) { out.writeByte(123); out.writeShort(anInt846); }
        // 125: respawn direction
        if (respawnDirection != (byte) 7) { out.writeByte(125); out.writeByte(respawnDirection); }
        // 127: render emote
        if (renderEmote != -1) { out.writeByte(127); out.writeShort(renderEmote); }
        // 128: opcode128Value
        if (opcode128Value != -1) { out.writeByte(128); out.writeByte(opcode128Value); }
        // 134: sound
        if (anInt876 != -1 || anInt842 != -1 || anInt884 != -1 || anInt871 != -1) {
            out.writeByte(134);
            out.writeShort(anInt876 == -1 ? 65535 : anInt876);
            out.writeShort(anInt842 == -1 ? 65535 : anInt842);
            out.writeShort(anInt884 == -1 ? 65535 : anInt884);
            out.writeShort(anInt871 == -1 ? 65535 : anInt871);
            out.writeByte(anInt875);
        }
        // 135: anInt833 / anInt874
        if (anInt833 != -1) {
            out.writeByte(135);
            out.writeByte(anInt833);
            out.writeShort(anInt874 == -1 ? 0 : anInt874);
        }
        // 136: anInt837 / anInt889
        if (anInt837 != -1) {
            out.writeByte(136);
            out.writeByte(anInt837);
            out.writeShort(anInt889 == -1 ? 0 : anInt889);
        }
        // 137: anInt872
        if (anInt872 != -1) { out.writeByte(137); out.writeShort(anInt872); }
        // 138: anInt901
        if (anInt901 != -1) { out.writeByte(138); out.writeBigSmart(anInt901); }
        // 139: anInt879
        if (anInt879 != -1) { out.writeByte(139); out.writeBigSmart(anInt879); }
        // 140: anInt850
        if (anInt850 != 255) { out.writeByte(140); out.writeByte(anInt850); }
        // 141: aBoolean849
        if (aBoolean849) out.writeByte(141);
        // 142: anInt870
        if (anInt870 != -1) { out.writeByte(142); out.writeShort(anInt870); }
        // 143: aBoolean856
        if (aBoolean856) out.writeByte(143);
        // 155: opcode 155 bytes
        if (aByte821 != 0 || aByte824 != 0 || aByte843 != 0 || aByte855 != 0) {
            out.writeByte(155);
            out.writeByte(aByte821);
            out.writeByte(aByte824);
            out.writeByte(aByte843);
            out.writeByte(aByte855);
        }
        // 158 / 159: flags
        if (hasOpcode158) out.writeByte(158);
        if (hasOpcode159) out.writeByte(159);
        // 160: anIntArray885
        if (anIntArray885 != null && anIntArray885.length > 0) {
            out.writeByte(160);
            out.writeByte(anIntArray885.length);
            for (int v : anIntArray885) out.writeBigSmart(v);
        }
        // 162: invisible
        if (aBoolean3190) out.writeByte(162);
        // 163: opcode163Value
        if (opcode163Value != -1) { out.writeByte(163); out.writeByte(opcode163Value); }
        // 164: opcode164a / opcode164b
        if (opcode164a != -1 && opcode164b != -1) {
            out.writeByte(164);
            out.writeShort(opcode164a);
            out.writeShort(opcode164b);
        }
        // 165: opcode165Value
        if (opcode165Value != -1) { out.writeByte(165); out.writeByte(opcode165Value); }
        // 168: opcode168Value
        if (opcode168Value != -1) { out.writeByte(168); out.writeByte(opcode168Value); }
        // 249: params map
        if (aClass180_832 != null && !aClass180_832.isEmpty()) {
            out.writeByte(249);
            out.writeByte(aClass180_832.size());
            for (Map.Entry<Integer, Object> entry : aClass180_832.entrySet()) {
                boolean isStr = entry.getValue() instanceof String;
                out.writeByte(isStr ? 1 : 0);
                out.writeMedium(entry.getKey());
                if (isStr) out.writeString((String) entry.getValue());
                else out.writeInt((Integer) entry.getValue());
            }
        }

        out.writeByte(0);
        return out.toByteArray();
    }

    public String toJson() { return new GsonBuilder().setPrettyPrinting().create().toJson(this); }
    public static NPCDefinition fromJson(String json) { return new Gson().fromJson(json, NPCDefinition.class); }

    @Override
    public String toString() { return id + " - " + name; }

    public NPCDefinition copy() {
        NPCDefinition c = new NPCDefinition();
        c.id = this.id;
        c.name = this.name;
        c.combatLevel = this.combatLevel;
        c.size = this.size;
        c.modelIds = this.modelIds != null ? Arrays.copyOf(this.modelIds, this.modelIds.length) : null;
        c.anIntArray892 = this.anIntArray892 != null ? Arrays.copyOf(this.anIntArray892, this.anIntArray892.length) : null;
        c.renderEmote = this.renderEmote;
        c.anInt853 = this.anInt853;
        c.anInt864 = this.anInt864;
        c.anInt899 = this.anInt899;
        c.aShortArray896 = this.aShortArray896 != null ? Arrays.copyOf(this.aShortArray896, this.aShortArray896.length) : null;
        c.aShortArray859 = this.aShortArray859 != null ? Arrays.copyOf(this.aShortArray859, this.aShortArray859.length) : null;
        c.aShortArray880 = this.aShortArray880 != null ? Arrays.copyOf(this.aShortArray880, this.aShortArray880.length) : null;
        c.aShortArray866 = this.aShortArray866 != null ? Arrays.copyOf(this.aShortArray866, this.aShortArray866.length) : null;
        c.aByteArray861 = this.aByteArray861 != null ? Arrays.copyOf(this.aByteArray861, this.aByteArray861.length) : null;
        c.options = Arrays.copyOf(this.options, this.options.length);
        c.isVisibleOnMap = this.isVisibleOnMap;
        c.headIcons = this.headIcons;
        c.aBoolean841 = this.aBoolean841;
        c.aBoolean3190 = this.aBoolean3190;
        c.anInt869 = this.anInt869;
        c.anInt897 = this.anInt897;
        c.aBoolean863 = this.aBoolean863;
        c.aBoolean852 = this.aBoolean852;
        c.aBoolean857 = this.aBoolean857;
        c.aBoolean849 = this.aBoolean849;
        c.aBoolean856 = this.aBoolean856;
        c.walkMask = this.walkMask;
        c.respawnDirection = this.respawnDirection;
        c.anInt844 = this.anInt844;
        c.anInt888 = this.anInt888;
        c.anIntArray845 = this.anIntArray845 != null ? Arrays.copyOf(this.anIntArray845, this.anIntArray845.length) : null;
        c.usedOpcode118 = this.usedOpcode118;
        c.anInt876 = this.anInt876;
        c.anInt842 = this.anInt842;
        c.anInt884 = this.anInt884;
        c.anInt871 = this.anInt871;
        c.anInt875 = this.anInt875;
        c.anInt833 = this.anInt833;
        c.anInt874 = this.anInt874;
        c.anInt837 = this.anInt837;
        c.anInt889 = this.anInt889;
        c.aShort862 = this.aShort862;
        c.aShort894 = this.aShort894;
        c.aByte851 = this.aByte851;
        c.aByte854 = this.aByte854;
        c.opcode115a = this.opcode115a;
        c.opcode115b = this.opcode115b;
        c.anInt836 = this.anInt836;
        c.anInt846 = this.anInt846;
        c.anInt901 = this.anInt901;
        c.anInt872 = this.anInt872;
        c.anInt879 = this.anInt879;
        c.anInt850 = this.anInt850;
        c.anInt870 = this.anInt870;
        c.aByte821 = this.aByte821;
        c.aByte824 = this.aByte824;
        c.aByte843 = this.aByte843;
        c.aByte855 = this.aByte855;
        c.hasOpcode158 = this.hasOpcode158;
        c.hasOpcode159 = this.hasOpcode159;
        c.anIntArray885 = this.anIntArray885 != null ? Arrays.copyOf(this.anIntArray885, this.anIntArray885.length) : null;
        c.opcode163Value = this.opcode163Value;
        c.opcode164a = this.opcode164a;
        c.opcode164b = this.opcode164b;
        c.opcode165Value = this.opcode165Value;
        c.opcode168Value = this.opcode168Value;
        c.opcode128Value = this.opcode128Value;
        if (this.anIntArrayArray840 != null) {
            c.anIntArrayArray840 = new int[this.anIntArrayArray840.length][];
            for (int i = 0; i < this.anIntArrayArray840.length; i++) {
                c.anIntArrayArray840[i] = this.anIntArrayArray840[i] != null
                        ? Arrays.copyOf(this.anIntArrayArray840[i], this.anIntArrayArray840[i].length) : null;
            }
        }
        if (this.aClass180_832 != null) {
            c.aClass180_832 = new HashMap<>(this.aClass180_832);
        }
        return c;
    }
}