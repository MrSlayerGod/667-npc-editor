package com.npceditor.ui;

import com.npceditor.def.NPCDefinition;
import com.npceditor.def.NPCDefinitionManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.function.Consumer;

/**
 * Left panel containing the searchable NPC list.
 */
public class NPCListPanel extends VBox {

    private final TextField searchField;
    private final ListView<NPCDefinition> npcList;
    private final Label countLabel;
    private final ObservableList<NPCDefinition> listItems;
    private NPCDefinitionManager manager;
    private Consumer<NPCDefinition> onSelectionChanged;
    private Runnable onNewNPC;
    private Consumer<NPCDefinition> onDuplicateNPC;
    private Consumer<NPCDefinition> onExportDat;
    private Consumer<NPCDefinition> onDeleteNPC;

    public NPCListPanel() {
        setSpacing(5);
        setPadding(new Insets(5));
        setPrefWidth(280);
        setMinWidth(240);

        // Search field
        searchField = new TextField();
        searchField.setPromptText("Search by ID or name...");
        searchField.textProperty().addListener((obs, oldVal, newVal) -> filterList(newVal));

        // Count label
        countLabel = new Label("NPCs: 0");
        countLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #888;");

        HBox searchRow = new HBox(5, searchField, countLabel);
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        // NPC list
        listItems = FXCollections.observableArrayList();
        npcList = new ListView<>(listItems);
        npcList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(NPCDefinition item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item.id + " - " + item.name);
                    if (item.combatLevel > 0) {
                        setStyle("-fx-text-fill: #2E7D32;");
                    } else {
                        setStyle("");
                    }
                }
            }
        });

        npcList.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (onSelectionChanged != null && newVal != null) {
                onSelectionChanged.accept(newVal);
            }
        });

        // Right-click context menu
        ContextMenu contextMenu = new ContextMenu();
        MenuItem newNpcItem = new MenuItem("New NPC...");
        newNpcItem.setOnAction(e -> { if (onNewNPC != null) onNewNPC.run(); });
        MenuItem duplicateItem = new MenuItem("Duplicate NPC...");
        duplicateItem.setOnAction(e -> {
            NPCDefinition sel = getSelected();
            if (sel != null && onDuplicateNPC != null) onDuplicateNPC.accept(sel);
        });
        MenuItem exportDatItem = new MenuItem("Export as .dat");
        exportDatItem.setOnAction(e -> {
            NPCDefinition sel = getSelected();
            if (sel != null && onExportDat != null) onExportDat.accept(sel);
        });
        MenuItem deleteItem = new MenuItem("Delete NPC");
        deleteItem.setStyle("-fx-text-fill: #c0392b;");
        deleteItem.setOnAction(e -> {
            NPCDefinition sel = getSelected();
            if (sel != null && onDeleteNPC != null) onDeleteNPC.accept(sel);
        });
        contextMenu.getItems().addAll(newNpcItem, duplicateItem, new SeparatorMenuItem(), exportDatItem, new SeparatorMenuItem(), deleteItem);
        npcList.setContextMenu(contextMenu);

        VBox.setVgrow(npcList, Priority.ALWAYS);
        getChildren().addAll(searchRow, npcList);
    }

    /**
     * Populates the list with definitions from the manager.
     */
    public void setManager(NPCDefinitionManager manager) {
        this.manager = manager;
        refreshList();
    }

    public void refreshList() {
        if (manager == null) return;
        Platform.runLater(() -> {
            String currentSearch = searchField.getText();
            if (currentSearch != null && !currentSearch.isEmpty()) {
                filterList(currentSearch);
            } else {
                List<NPCDefinition> sorted = manager.getSorted();
                listItems.setAll(sorted);
                countLabel.setText("NPCs: " + sorted.size());
            }
        });
    }

    private void filterList(String query) {
        if (manager == null) return;

        if (query == null || query.trim().isEmpty()) {
            List<NPCDefinition> sorted = manager.getSorted();
            listItems.setAll(sorted);
            countLabel.setText("NPCs: " + sorted.size());
        } else {
            List<NPCDefinition> results = manager.search(query);
            listItems.setAll(results);
            countLabel.setText("Found: " + results.size());
        }
    }

    /**
     * Sets the callback for when a different NPC is selected.
     */
    public void setOnSelectionChanged(Consumer<NPCDefinition> callback) {
        this.onSelectionChanged = callback;
    }

    public void setOnNewNPC(Runnable callback) {
        this.onNewNPC = callback;
    }

    public void setOnDuplicateNPC(Consumer<NPCDefinition> callback) {
        this.onDuplicateNPC = callback;
    }

    public void setOnExportDat(Consumer<NPCDefinition> callback) {
        this.onExportDat = callback;
    }

    public void setOnDeleteNPC(Consumer<NPCDefinition> callback) {
        this.onDeleteNPC = callback;
    }

    public void clearSelection() {
        npcList.getSelectionModel().clearSelection();
    }

    /**
     * Selects an NPC by ID in the list.
     */
    public void selectNPC(int id) {
        for (NPCDefinition def : listItems) {
            if (def.id == id) {
                npcList.getSelectionModel().select(def);
                npcList.scrollTo(def);
                return;
            }
        }
    }

    /**
     * Gets the currently selected definition.
     */
    public NPCDefinition getSelected() {
        return npcList.getSelectionModel().getSelectedItem();
    }
}
