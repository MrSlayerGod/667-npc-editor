package com.npceditor.ui;

import com.npceditor.cache.Cache;
import com.npceditor.def.NPCDefinition;
import com.npceditor.def.NPCDefinitionManager;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Main application window for the RS 667 NPC Definition Editor.
 */
public class MainWindow {

    private final Stage stage;
    private Cache cache;
    private NPCDefinitionManager manager;

    private final NPCListPanel listPanel;
    private final NPCEditorPanel editorPanel;
    private final Label footerLabel;

    private boolean darkTheme = true;
    private Scene scene;

    private static final int MAX_RECENT = 5;
    private final List<String> recentCaches = new ArrayList<>();
    private final Preferences prefs = Preferences.userNodeForPackage(MainWindow.class);
    private Menu recentMenu;

    public MainWindow(Stage stage) {
        this.stage = stage;
        this.listPanel = new NPCListPanel();
        this.editorPanel = new NPCEditorPanel();
        this.footerLabel = new Label("Ready - No cache loaded");
    }

    public void show() {
        ToolBar toolbar = createToolbar();
        MenuBar menuBar = createMenuBar();

        SplitPane splitPane = new SplitPane();
        splitPane.getItems().addAll(listPanel, editorPanel);
        splitPane.setDividerPositions(0.25);

        // Prevent the list panel from disappearing on resize
        SplitPane.setResizableWithParent(listPanel, false);

        footerLabel.getStyleClass().add("footer-label");
        footerLabel.setMaxWidth(Double.MAX_VALUE);

        VBox root = new VBox();
        root.getChildren().addAll(menuBar, toolbar, splitPane, footerLabel);
        VBox.setVgrow(splitPane, Priority.ALWAYS);

        // Selection Wire-up: Load the definition into the right panel when clicked
        listPanel.setOnSelectionChanged(def -> {
            if (def != null) {
                editorPanel.loadDefinition(def);
            }
        });

        listPanel.setOnNewNPC(this::createNewNPC);
        listPanel.setOnDuplicateNPC(this::duplicateNPC);
        listPanel.setOnExportDat(this::exportDat);
        listPanel.setOnDeleteNPC(this::deleteNPC);

        scene = new Scene(root, 1100, 750);
        applyTheme();
        stage.setScene(scene);
        loadRecentPrefs();
        updateRecentMenu();
        stage.setTitle("RS 667 NPC Definition Editor");
        stage.show();

        // Keyboard shortcuts
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN), this::saveCurrentNPC);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.O, KeyCombination.CONTROL_DOWN), this::loadCacheDialog);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.G, KeyCombination.CONTROL_DOWN), this::goToNPCDialog);
    }

    private ToolBar createToolbar() {
        Button loadBtn = new Button("Load Cache");
        loadBtn.setOnAction(e -> loadCacheDialog());

        Button saveBtn = new Button("Save NPC");
        saveBtn.setOnAction(e -> saveCurrentNPC());

        Button goToBtn = new Button("Open NPC ID");
        goToBtn.setOnAction(e -> goToNPCDialog());

        Button exportJsonBtn = new Button("Export JSON");
        exportJsonBtn.setOnAction(e -> exportJson());

        Button importJsonBtn = new Button("Import JSON");
        importJsonBtn.setOnAction(e -> importJson());

        Button saveAllBtn = new Button("Save All Modified");
        saveAllBtn.setOnAction(e -> saveAllModified());

        Button themeBtn = new Button("\uD83C\uDF19 Dark");
        themeBtn.getStyleClass().add("theme-toggle");
        themeBtn.setOnAction(e -> {
            darkTheme = !darkTheme;
            applyTheme();
            themeBtn.setText(darkTheme ? "\uD83C\uDF19 Dark" : "\u2600 Light");
        });

        Pane spacer = new Pane();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ToolBar bar = new ToolBar(loadBtn, saveBtn, goToBtn, new Separator(), exportJsonBtn, importJsonBtn, new Separator(), saveAllBtn);
        bar.getItems().addAll(spacer, themeBtn);
        return bar;
    }

    private void applyTheme() {
        if (scene == null) return;
        scene.getStylesheets().clear();
        String resource = darkTheme ? "/css/rs-dark.css" : "/css/rs-light.css";
        URL url = getClass().getResource(resource);
        if (url != null) {
            scene.getStylesheets().add(url.toExternalForm());
        }
    }

    private MenuBar createMenuBar() {
        Menu fileMenu = new Menu("File");
        MenuItem loadItem = new MenuItem("Load Cache...");
        loadItem.setOnAction(e -> loadCacheDialog());
        MenuItem saveItem = new MenuItem("Save NPC");
        saveItem.setOnAction(e -> saveCurrentNPC());
        recentMenu = new Menu("Open Recent");
        MenuItem exitItem = new MenuItem("Exit");
        exitItem.setOnAction(e -> Platform.exit());
        fileMenu.getItems().addAll(loadItem, recentMenu, saveItem, new SeparatorMenuItem(), exitItem);

        Menu editMenu = new Menu("Edit");
        MenuItem goToItem = new MenuItem("Go to NPC...");
        goToItem.setOnAction(e -> goToNPCDialog());
        editMenu.getItems().add(goToItem);

        Menu viewMenu = new Menu("View");
        MenuItem toggleThemeItem = new MenuItem("Toggle Light/Dark Theme");
        toggleThemeItem.setOnAction(e -> {
            darkTheme = !darkTheme;
            applyTheme();
        });
        viewMenu.getItems().add(toggleThemeItem);

        return new MenuBar(fileMenu, editMenu, viewMenu);
    }

    private void loadCacheDialog() {
        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle("Select RS 667 Cache Directory");
        File dir = dc.showDialog(stage);
        if (dir != null) {
            loadCache(dir.toPath());
        }
    }

    private void loadCache(Path cacheDir) {
        footerLabel.setText("Loading cache...");

        new Thread(() -> {
            try {
                if (cache != null) cache.close();

                if (Files.notExists(cacheDir)) throw new IOException("Path does not exist.");
                cache = new Cache(cacheDir);
                cache.open();

                manager = new NPCDefinitionManager(cache);
                manager.loadAll();

                int loadedCount = manager.getCount();
                Platform.runLater(() -> {
                    listPanel.setManager(manager);
                    footerLabel.setText("Loaded " + loadedCount + " NPCs.");
                    stage.setTitle("RS 667 NPC Editor - " + cacheDir.getFileName());
                    addToRecent(cacheDir.toAbsolutePath().toString());
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    footerLabel.setText("Load Error.");
                    showError("Failed to load cache", e.getMessage());
                });
            }
        }).start();
    }

    private void saveCurrentNPC() {
        if (manager == null) return;

        // Pull values from UI into the current definition object
        NPCDefinition def = editorPanel.saveToDefinition();
        if (def == null) return;

        try {
            manager.save(def);
            listPanel.refreshList(); // Update the name in the list if changed
            footerLabel.setText("Saved NPC " + def.id + " to cache.");
        } catch (IOException e) {
            showError("Save Failed", e.getMessage());
        }
    }

    private void goToNPCDialog() {
        if (manager == null) return;

        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Go to NPC");
        dialog.setHeaderText("Enter NPC ID:");

        dialog.showAndWait().ifPresent(input -> {
            try {
                int id = Integer.parseInt(input.trim());
                if (manager.get(id) != null) {
                    listPanel.selectNPC(id);
                } else {
                    showError("Not Found", "NPC ID " + id + " does not exist.");
                }
            } catch (NumberFormatException e) {
                showError("Invalid ID", "Please enter a numeric ID.");
            }
        });
    }

    private void exportJson() {
        NPCDefinition def = editorPanel.getCurrentDef();
        if (def == null) return;

        editorPanel.saveToDefinition(); // Sync UI to object before export

        FileChooser fc = new FileChooser();
        fc.setTitle("Export JSON");
        fc.setInitialFileName("npc_" + def.id + ".json");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));

        File file = fc.showSaveDialog(stage);
        if (file != null) {
            try {
                Files.writeString(file.toPath(), def.toJson());
                footerLabel.setText("Exported " + file.getName());
            } catch (IOException e) {
                showError("Export Error", e.getMessage());
            }
        }
    }

    private void importJson() {
        if (manager == null) return;

        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));
        File file = fc.showOpenDialog(stage);

        if (file != null) {
            try {
                String json = Files.readString(file.toPath());
                NPCDefinition def = NPCDefinition.fromJson(json);

                manager.save(def);
                listPanel.refreshList();
                listPanel.selectNPC(def.id);
                editorPanel.loadDefinition(def); // Refresh the UI fields
                footerLabel.setText("Imported " + def.id);
            } catch (Exception e) {
                showError("Import Error", e.getMessage());
            }
        }
    }

    private void createNewNPC() {
        if (manager == null) {
            showError("No Cache Loaded", "Load a cache first before creating a new NPC.");
            return;
        }

        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("New NPC");
        dialog.setHeaderText("Enter NPC ID:");
        dialog.setContentText("ID:");

        dialog.showAndWait().ifPresent(input -> {
            try {
                int id = Integer.parseInt(input.trim());
                if (id < 0) {
                    showError("Invalid ID", "NPC ID must be a non-negative integer.");
                    return;
                }
                if (manager.get(id) != null) {
                    showError("Already Exists", "NPC ID " + id + " already exists. Open it with 'Open NPC ID'.");
                    return;
                }

                NPCDefinition newDef = NPCDefinition.createEmpty(id);
                try {
                    manager.save(newDef);
                    listPanel.refreshList();
                    listPanel.selectNPC(id);
                    editorPanel.loadDefinition(newDef);
                    footerLabel.setText("Created new NPC " + id);
                } catch (IOException e) {
                    showError("Save Failed", e.getMessage());
                }
            } catch (NumberFormatException e) {
                showError("Invalid ID", "Please enter a numeric ID.");
            }
        });
    }

    private void duplicateNPC(NPCDefinition source) {
        if (manager == null) return;

        // Sync editor fields into the source first
        NPCDefinition current = editorPanel.getCurrentDef();
        if (current != null && current.id == source.id) {
            editorPanel.saveToDefinition();
        }

        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Duplicate NPC");
        dialog.setHeaderText("Duplicating NPC " + source.id + " - " + source.name);
        dialog.setContentText("New ID:");

        dialog.showAndWait().ifPresent(input -> {
            try {
                int newId = Integer.parseInt(input.trim());
                if (newId < 0) {
                    showError("Invalid ID", "NPC ID must be a non-negative integer.");
                    return;
                }
                if (manager.get(newId) != null) {
                    showError("Already Exists", "NPC ID " + newId + " already exists.");
                    return;
                }

                NPCDefinition copy = source.copy();
                copy.id = newId;
                try {
                    manager.save(copy);
                    listPanel.refreshList();
                    listPanel.selectNPC(newId);
                    editorPanel.loadDefinition(copy);
                    footerLabel.setText("Duplicated NPC " + source.id + " → " + newId);
                } catch (IOException e) {
                    showError("Save Failed", e.getMessage());
                }
            } catch (NumberFormatException e) {
                showError("Invalid ID", "Please enter a numeric ID.");
            }
        });
    }

    private void exportDat(NPCDefinition def) {
        // Sync UI fields before export if this is the active NPC
        NPCDefinition current = editorPanel.getCurrentDef();
        if (current != null && current.id == def.id) {
            editorPanel.saveToDefinition();
        }

        FileChooser fc = new FileChooser();
        fc.setTitle("Export NPC as .dat");
        fc.setInitialFileName("npc_" + def.id + ".dat");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("DAT Files", "*.dat"));

        File file = fc.showSaveDialog(stage);
        if (file != null) {
            try {
                Files.write(file.toPath(), def.encode());
                footerLabel.setText("Exported " + file.getName());
            } catch (IOException e) {
                showError("Export Error", e.getMessage());
            }
        }
    }

    private void deleteNPC(NPCDefinition def) {
        if (manager == null) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete NPC");
        confirm.setHeaderText("Delete NPC " + def.id + " - " + def.name + "?");
        confirm.setContentText("This will permanently remove the NPC from the cache. This cannot be undone.");
        confirm.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                try {
                    int deletedId = def.id;
                    manager.delete(deletedId);
                    listPanel.refreshList();
                    listPanel.clearSelection();
                    // Clear the editor panel if it was showing the deleted NPC
                    NPCDefinition current = editorPanel.getCurrentDef();
                    if (current != null && current.id == deletedId) {
                        editorPanel.clear();
                    }
                    footerLabel.setText("Deleted NPC " + deletedId + ".");
                } catch (IOException e) {
                    showError("Delete Failed", e.getMessage());
                }
            }
        });
    }

    private void saveAllModified() {
        saveCurrentNPC(); // For now, saves the active one.
    }

    private void loadRecentPrefs() {
        recentCaches.clear();
        for (int i = 0; i < MAX_RECENT; i++) {
            String path = prefs.get("recent_" + i, null);
            if (path != null) recentCaches.add(path);
        }
    }

    private void addToRecent(String path) {
        recentCaches.remove(path);
        recentCaches.add(0, path);
        while (recentCaches.size() > MAX_RECENT) recentCaches.remove(recentCaches.size() - 1);
        for (int i = 0; i < recentCaches.size(); i++) prefs.put("recent_" + i, recentCaches.get(i));
        for (int i = recentCaches.size(); i < MAX_RECENT; i++) prefs.remove("recent_" + i);
        updateRecentMenu();
    }

    private void updateRecentMenu() {
        if (recentMenu == null) return;
        recentMenu.getItems().clear();
        if (recentCaches.isEmpty()) {
            MenuItem none = new MenuItem("(none)");
            none.setDisable(true);
            recentMenu.getItems().add(none);
        } else {
            for (String path : recentCaches) {
                MenuItem item = new MenuItem(path);
                item.setOnAction(e -> loadCache(Paths.get(path)));
                recentMenu.getItems().add(item);
            }
        }
    }

    private void showError(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setContentText(content);
        alert.showAndWait();
    }
}