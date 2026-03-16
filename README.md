# RS 667 NPC Definition Editor

A standalone JavaFX-based NPC definition editor for RuneScape 667 revision caches. Designed as a reliable replacement for Valkyr Cache Suite's NPC editor.

## Features

- **Full 667 opcode support** — reads and writes all standard NPC definition fields
- **Searchable NPC list** — filter by ID or name
- **Tabbed editor** — General, Animations, Models, Colors/Textures, Options, Morphism
- **Safe cache writing** — appends new data sectors (never overwrites existing data)
- **JSON import/export** — backup and share individual NPC definitions
- **Keyboard shortcuts** — Ctrl+S save, Ctrl+O load cache, Ctrl+G go to NPC ID

## Requirements

- **Java 17+** (JDK, not JRE)
- **Maven 3.8+**

## Building

```bash
# Clone/download the project, then:
cd npc-editor

# Compile and package
mvn clean package -DskipTests

# The fat JAR will be at:
# target/rs667-npc-editor-1.0.0.jar
```

## Running

```bash
java -jar target/rs667-npc-editor-1.0.0.jar
```

If you get a JavaFX module error on newer JDKs, use:

```bash
java --add-opens javafx.controls/javafx.scene.control=ALL-UNNAMED \
     --add-opens javafx.graphics/javafx.scene=ALL-UNNAMED \
     -jar target/rs667-npc-editor-1.0.0.jar
```

Or run via Maven directly:

```bash
mvn javafx:run
```

## Usage

1. **Load Cache** — Click "Load Cache" or press Ctrl+O. Select the directory containing your 667 cache files (`main_file_cache.dat2`, `main_file_cache.idx0`, etc.)
2. **Browse NPCs** — The left panel shows all loaded NPCs. Use the search box to filter by name or ID.
3. **Edit** — Select an NPC. Edit fields in the tabbed editor on the right.
4. **Save** — Click "Save NPC" or press Ctrl+S to write changes back to the cache.
5. **Go to NPC** — Press Ctrl+G to jump directly to a specific NPC ID.

## Cache Structure

The editor expects a standard RS2 (667 revision) cache directory containing:

```
your-cache-dir/
├── main_file_cache.dat2
├── main_file_cache.idx0
├── main_file_cache.idx1
├── ...
├── main_file_cache.idx18    ← NPC definitions
├── ...
└── main_file_cache.idx255   ← Reference table
```

## Editor Tabs

| Tab | Fields |
|-----|--------|
| **General** | ID, Name, Combat Level, Size, Width/Height Scale, Head Icon, Ambient, Contrast, Rotation, Walk Mask, Respawn Direction, Visibility flags |
| **Animations** | Stand, Walk, Rotate 180/90CW/90CCW, Render Animation |
| **Models** | Model IDs, Chat Head Model IDs |
| **Colors / Textures** | Original/Modified color pairs, Original/Modified texture pairs |
| **Options** | Right-click menu options (Talk-to, Attack, etc.) |
| **Morphism** | VarBit, Setting ID, Morphism NPC IDs |

## JSON Export/Import

Export any NPC to a `.json` file for backup, sharing, or version control. Import JSON files to overwrite or add NPCs. Format example:

```json
{
  "id": 1,
  "name": "Man",
  "combatLevel": 2,
  "size": 1,
  "options": ["Talk-to", "Attack", null, null, null],
  "modelIds": [230, 246, 262, 268, 292],
  "standAnimation": 808,
  "walkAnimation": 819
}
```

## How Saving Works

The editor uses an **append-only** write strategy:

1. The modified NPC definition is encoded back to binary opcodes
2. The binary data is compressed (GZIP) and wrapped in a container
3. New sectors are appended to the **end** of `main_file_cache.dat2`
4. The index entry in `main_file_cache.idx18` is updated to point to the new sectors

This approach avoids overwriting any existing data sectors, minimizing the risk of cache corruption. Old sectors become unreferenced but the cache remains valid.

## Backup

**Always back up your cache directory before making changes.** While the editor is designed to be safe, it's good practice to keep backups.

## Troubleshooting

- **"main_file_cache.dat2 not found"** — Make sure you selected the correct cache directory
- **"Index 18 not found"** — Your cache may not have NPC definitions at index 18. Some custom caches use different index numbers.
- **BZIP2 errors** — Most 667 caches use GZIP compression. If yours uses BZIP2, ensure the Apache Commons Compress library is included (it is in the fat JAR).
- **"Unknown NPC opcode"** — The NPC has opcodes from a different revision. The definition will still load but some custom fields may be missing.

## Project Structure

```
npc-editor/
├── pom.xml
├── README.md
└── src/main/java/com/npceditor/
    ├── App.java              ← JavaFX Application
    ├── Launcher.java         ← Fat JAR entry point
    ├── cache/
    │   ├── Cache.java        ← Cache file I/O
    │   ├── Container.java    ← Compression handling
    │   ├── ReferenceTable.java ← Index metadata
    │   ├── RSInputStream.java  ← Binary reader
    │   └── RSOutputStream.java ← Binary writer
    ├── def/
    │   ├── NPCDefinition.java       ← NPC model + codec
    │   └── NPCDefinitionManager.java ← Load/save manager
    └── ui/
        ├── MainWindow.java    ← Main window + toolbar
        ├── NPCEditorPanel.java ← Tabbed editor
        └── NPCListPanel.java  ← Searchable list
```

## License

Free to use for RSPS development. No warranty.
