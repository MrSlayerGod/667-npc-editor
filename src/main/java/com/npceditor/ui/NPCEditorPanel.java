package com.npceditor.ui;

import com.npceditor.def.NPCDefinition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Full fixed Right panel for the NPC editor.
 * Matches the obfuscated fields in NPCDefinition.java.
 */
public class NPCEditorPanel extends VBox {

    private NPCDefinition currentDef;

    // ── General tab fields ──
    private final TextField idField = new TextField();
    private final TextField nameField = new TextField();
    private final Spinner<Integer> combatLevelSpinner = new Spinner<>(-1, 65535, -1);
    private final Spinner<Integer> sizeSpinner = new Spinner<>(1, 25, 1);
    private final Spinner<Integer> widthScaleSpinner = new Spinner<>(1, 2048, 128);
    private final Spinner<Integer> heightScaleSpinner = new Spinner<>(1, 2048, 128);
    private final Spinner<Integer> headIconSpinner = new Spinner<>(-1, 65535, -1);
    private final Spinner<Integer> ambientSpinner = new Spinner<>(-128, 127, 0);
    private final Spinner<Integer> contrastSpinner = new Spinner<>(-128, 127, 0);
    private final Spinner<Integer> walkMaskSpinner = new Spinner<>(0, 255, 0);
    private final Spinner<Integer> respawnDirSpinner = new Spinner<>(0, 7, 7);
    private final CheckBox visibleOnMinimapCB = new CheckBox("Visible on Minimap");
    private final CheckBox isClickableCB = new CheckBox("Clickable");
    private final CheckBox invisibleCB = new CheckBox("Invisible");
    private final CheckBox hasRenderPriorityCB = new CheckBox("Render Priority");

    // ── Animation tab fields ──
    private final TextField renderEmoteField = new TextField(); // Mapping to renderEmote

    // ── Model tab fields ──
    private final TextArea modelIdsArea = new TextArea();
    private final TextArea chatHeadIdsArea = new TextArea();

    // ── Colors tab fields ──
    private final TextArea originalColorsArea = new TextArea();
    private final TextArea modifiedColorsArea = new TextArea();
    private final TextArea originalTexturesArea = new TextArea();
    private final TextArea modifiedTexturesArea = new TextArea();

    // ── Options tab fields ──
    // All 5 slots map 1:1 to cache opcodes 30-34.
    // Slot 2 (opcode 31) = "Attack" for combat NPCs — the client sends a dedicated
    // attack packet for it, NOT an option packet. Custom non-combat options should
    // use slots 1, 3, 4, 5 and leave slot 2 blank (or "Attack" for combat NPCs).
    private final TextField[] optionFields = new TextField[5];

    // ── Client Scripts tab fields ──
    private final TextArea clientScriptsArea = new TextArea();

    // ── Morphism tab fields ──
    private final TextField varBitField = new TextField();
    private final TextField settingIdField = new TextField();
    private final TextArea morphismIdsArea = new TextArea();

    private final Label statusLabel = new Label("No NPC loaded");

    public NPCEditorPanel() {
        setSpacing(5);
        setPadding(new Insets(5));

        for (int i = 0; i < 5; i++) {
            optionFields[i] = new TextField();
        }

        idField.setEditable(false);
        idField.getStyleClass().add("readonly-field");

        configureSpinner(combatLevelSpinner);
        configureSpinner(sizeSpinner);
        configureSpinner(widthScaleSpinner);
        configureSpinner(heightScaleSpinner);
        configureSpinner(headIconSpinner);
        configureSpinner(ambientSpinner);
        configureSpinner(contrastSpinner);
        configureSpinner(walkMaskSpinner);
        configureSpinner(respawnDirSpinner);

        modelIdsArea.setPrefRowCount(3);
        chatHeadIdsArea.setPrefRowCount(2);
        morphismIdsArea.setPrefRowCount(3);
        clientScriptsArea.setPrefRowCount(12);
        clientScriptsArea.setPromptText("KEY: 123, VALUE: someValue\nKEY: 456, VALUE: 789");
        originalColorsArea.setPrefRowCount(3);
        modifiedColorsArea.setPrefRowCount(3);
        originalTexturesArea.setPrefRowCount(3);
        modifiedTexturesArea.setPrefRowCount(3);

        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.getTabs().addAll(
                createGeneralTab(),
                createAnimationsTab(),
                createModelsTab(),
                createColorsTab(),
                createOptionsTab(),
                createMorphismTab(),
                createClientScriptsTab()
        );

        statusLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #666;");

        VBox.setVgrow(tabPane, Priority.ALWAYS);
        getChildren().addAll(tabPane, statusLabel);
    }

    private void configureSpinner(Spinner<Integer> spinner) {
        spinner.setEditable(true);
        spinner.setPrefWidth(120);
        spinner.focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
            if (!isNowFocused) {
                try {
                    String text = spinner.getEditor().getText();
                    spinner.getValueFactory().setValue(Integer.parseInt(text));
                } catch (NumberFormatException e) {
                    spinner.getEditor().setText(spinner.getValue().toString());
                }
            }
        });
    }

    // ── Tab Builders ──

    private Tab createGeneralTab() {
        GridPane grid = createGrid();
        int row = 0;
        addRow(grid, row++, "NPC ID:", idField);
        addRow(grid, row++, "Name:", nameField);
        addRow(grid, row++, "Combat Level:", combatLevelSpinner);
        addRow(grid, row++, "Size:", sizeSpinner);
        addRow(grid, row++, "Width Scale:", widthScaleSpinner);
        addRow(grid, row++, "Height Scale:", heightScaleSpinner);
        addRow(grid, row++, "Head Icon:", headIconSpinner);
        addRow(grid, row++, "Ambient:", ambientSpinner);
        addRow(grid, row++, "Contrast:", contrastSpinner);
        addRow(grid, row++, "Walk Mask:", walkMaskSpinner);
        addRow(grid, row++, "Respawn Dir:", respawnDirSpinner);

        FlowPane checks = new FlowPane(10, 5);
        checks.getChildren().addAll(visibleOnMinimapCB, isClickableCB, invisibleCB, hasRenderPriorityCB);
        grid.add(checks, 0, row++, 2, 1);

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        Tab tab = new Tab("General");
        tab.setContent(scroll);
        return tab;
    }

    private Tab createAnimationsTab() {
        GridPane grid = createGrid();
        addRow(grid, 0, "Render Emote:", renderEmoteField);
        renderEmoteField.setPromptText("-1 = none");
        Tab tab = new Tab("Animations");
        tab.setContent(grid);
        return tab;
    }

    private Tab createModelsTab() {
        VBox box = new VBox(10, new Label("Model IDs:"), modelIdsArea, new Label("Chat Head IDs:"), chatHeadIdsArea);
        box.setPadding(new Insets(10));
        Tab tab = new Tab("Models");
        tab.setContent(box);
        return tab;
    }

    private Tab createColorsTab() {
        GridPane grid = new GridPane();
        grid.setHgap(10); grid.setVgap(10); grid.setPadding(new Insets(10));
        grid.add(new Label("Orig Colors:"), 0, 0); grid.add(new Label("Mod Colors:"), 1, 0);
        grid.add(originalColorsArea, 0, 1); grid.add(modifiedColorsArea, 1, 1);
        grid.add(new Label("Orig Textures:"), 0, 2); grid.add(new Label("Mod Textures:"), 1, 2);
        grid.add(originalTexturesArea, 0, 3); grid.add(modifiedTexturesArea, 1, 3);

        ColumnConstraints col = new ColumnConstraints();
        col.setPercentWidth(50);
        grid.getColumnConstraints().addAll(col, col);
        Tab tab = new Tab("Colors/Textures");
        tab.setContent(grid);
        return tab;
    }

    private Tab createOptionsTab() {
        GridPane grid = createGrid();
        addRow(grid, 0, "Option 1:", optionFields[0]);
        addRow(grid, 1, "Option 2 (Attack):", optionFields[1]);
        addRow(grid, 2, "Option 3:", optionFields[2]);
        addRow(grid, 3, "Option 4:", optionFields[3]);
        addRow(grid, 4, "Option 5:", optionFields[4]);
        Label hint = new Label("Note: Option 2 = Attack slot. Custom options use slots 1, 3, 4, 5.");
        hint.setStyle("-fx-text-fill: #777; -fx-font-size: 10px;");
        grid.add(hint, 0, 5, 2, 1);
        Tab tab = new Tab("Options");
        tab.setContent(grid);
        return tab;
    }

    private Tab createMorphismTab() {
        GridPane grid = createGrid();
        addRow(grid, 0, "VarBit:", varBitField);
        addRow(grid, 1, "Setting ID:", settingIdField);
        VBox box = new VBox(10, grid, new Label("Morphism NPC IDs:"), morphismIdsArea);
        box.setPadding(new Insets(10));
        Tab tab = new Tab("Morphism");
        tab.setContent(box);
        return tab;
    }

    private Tab createClientScriptsTab() {
        Label formatLabel = new Label("One entry per line — format:  KEY: <int>, VALUE: <int or string>");
        formatLabel.setStyle("-fx-text-fill: #777; -fx-font-size: 10px;");
        VBox box = new VBox(6, formatLabel, clientScriptsArea);
        box.setPadding(new Insets(10));
        VBox.setVgrow(clientScriptsArea, Priority.ALWAYS);
        Tab tab = new Tab("Client Scripts");
        tab.setContent(box);
        return tab;
    }

    // ── Data Binding Logic (Fixed Variable Names) ──

    public void loadDefinition(NPCDefinition def) {
        this.currentDef = def;

        idField.setText(String.valueOf(def.id));
        nameField.setText(def.name);
        combatLevelSpinner.getValueFactory().setValue(def.combatLevel);
        sizeSpinner.getValueFactory().setValue(def.size);

        widthScaleSpinner.getValueFactory().setValue(def.anInt864);
        heightScaleSpinner.getValueFactory().setValue(def.anInt899);
        headIconSpinner.getValueFactory().setValue(def.headIcons);
        ambientSpinner.getValueFactory().setValue(def.anInt869);
        contrastSpinner.getValueFactory().setValue(def.anInt897 / 5);
        walkMaskSpinner.getValueFactory().setValue((int) def.walkMask);
        respawnDirSpinner.getValueFactory().setValue((int) def.respawnDirection);

        visibleOnMinimapCB.setSelected(def.isVisibleOnMap);
        isClickableCB.setSelected(def.aBoolean841);
        invisibleCB.setSelected(def.aBoolean3190);
        hasRenderPriorityCB.setSelected(def.aBoolean863);

        renderEmoteField.setText(String.valueOf(def.renderEmote));
        modelIdsArea.setText(intArrayToString(def.modelIds));
        chatHeadIdsArea.setText(intArrayToString(def.anIntArray892));

        originalColorsArea.setText(shortArrayToString(def.aShortArray896));
        modifiedColorsArea.setText(shortArrayToString(def.aShortArray859));
        originalTexturesArea.setText(shortArrayToString(def.aShortArray880));
        modifiedTexturesArea.setText(shortArrayToString(def.aShortArray866));

        for (int i = 0; i < 5; i++) {
            optionFields[i].setText(def.options[i] != null ? def.options[i] : "");
        }

        varBitField.setText(String.valueOf(def.anInt844));
        settingIdField.setText(String.valueOf(def.anInt888));
        morphismIdsArea.setText(intArrayToString(def.anIntArray845));

        if (def.aClass180_832 == null || def.aClass180_832.isEmpty()) {
            clientScriptsArea.setText("");
        } else {
            StringBuilder sb = new StringBuilder();
            for (java.util.Map.Entry<Integer, Object> entry : def.aClass180_832.entrySet()) {
                sb.append("KEY: ").append(entry.getKey()).append(", VALUE: ").append(entry.getValue()).append("\n");
            }
            clientScriptsArea.setText(sb.toString().trim());
        }

        statusLabel.setText("Loaded NPC " + def.id);
    }

    public NPCDefinition saveToDefinition() {
        if (currentDef == null) return null;
        try {
            currentDef.name = nameField.getText();
            currentDef.combatLevel = combatLevelSpinner.getValue();
            currentDef.size = sizeSpinner.getValue();
            currentDef.anInt864 = widthScaleSpinner.getValue();
            currentDef.anInt899 = heightScaleSpinner.getValue();
            currentDef.headIcons = headIconSpinner.getValue();
            currentDef.anInt869 = ambientSpinner.getValue();
            currentDef.anInt897 = contrastSpinner.getValue() * 5;
            currentDef.walkMask = (byte) walkMaskSpinner.getValue().intValue();
            currentDef.respawnDirection = (byte) respawnDirSpinner.getValue().intValue();
            currentDef.isVisibleOnMap = visibleOnMinimapCB.isSelected();
            currentDef.aBoolean841 = isClickableCB.isSelected();
            currentDef.aBoolean3190 = invisibleCB.isSelected();
            currentDef.aBoolean863 = hasRenderPriorityCB.isSelected();

            currentDef.renderEmote = parseIntSafe(renderEmoteField.getText(), -1);
            currentDef.modelIds = parseIntArray(modelIdsArea.getText());
            currentDef.anIntArray892 = parseIntArray(chatHeadIdsArea.getText());

            currentDef.aShortArray896 = parseShortArray(originalColorsArea.getText());
            currentDef.aShortArray859 = parseShortArray(modifiedColorsArea.getText());
            currentDef.aShortArray880 = parseShortArray(originalTexturesArea.getText());
            currentDef.aShortArray866 = parseShortArray(modifiedTexturesArea.getText());

            for (int i = 0; i < 5; i++) {
                String val = optionFields[i].getText().trim();
                currentDef.options[i] = val.isEmpty() ? null : val;
            }

            currentDef.anInt844 = parseIntSafe(varBitField.getText(), -1);
            currentDef.anInt888 = parseIntSafe(settingIdField.getText(), -1);
            currentDef.anIntArray845 = parseIntArray(morphismIdsArea.getText());

            String csText = clientScriptsArea.getText().trim();
            if (csText.isEmpty()) {
                currentDef.aClass180_832 = null;
            } else {
                java.util.HashMap<Integer, Object> scripts = new java.util.HashMap<>();
                for (String line : csText.split("\\n")) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    try {
                        String[] parts = line.split(",", 2);
                        int key = Integer.parseInt(parts[0].split(":")[1].trim());
                        String raw = parts[1].split(":", 2)[1].trim();
                        Object value;
                        try { value = Integer.parseInt(raw); } catch (NumberFormatException e2) { value = raw; }
                        scripts.put(key, value);
                    } catch (Exception ignored) {}
                }
                currentDef.aClass180_832 = scripts.isEmpty() ? null : scripts;
            }

            statusLabel.setText("Saved changes for NPC " + currentDef.id);
            return currentDef;
        } catch (Exception e) {
            statusLabel.setText("Error saving: " + e.getMessage());
            return null;
        }
    }

    // ── Helpers ──

    private GridPane createGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(10); grid.setVgap(8); grid.setPadding(new Insets(10));
        ColumnConstraints c1 = new ColumnConstraints(120);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(c1, c2);
        return grid;
    }

    private void addRow(GridPane grid, int row, String labelText, javafx.scene.Node field) {
        Label label = new Label(labelText);
        label.setAlignment(Pos.CENTER_RIGHT);
        label.setMaxWidth(Double.MAX_VALUE);
        grid.add(label, 0, row);
        grid.add(field, 1, row);
    }

    private String intArrayToString(int[] arr) {
        if (arr == null) return "";
        return Arrays.stream(arr).mapToObj(String::valueOf).collect(Collectors.joining(", "));
    }

    private String shortArrayToString(short[] arr) {
        if (arr == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            sb.append(arr[i]).append(i == arr.length - 1 ? "" : ", ");
        }
        return sb.toString();
    }

    private int[] parseIntArray(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        try {
            return Arrays.stream(text.split("[,\\s]+")).filter(s -> !s.isEmpty()).mapToInt(Integer::parseInt).toArray();
        } catch (Exception e) { return null; }
    }

    private short[] parseShortArray(String text) {
        int[] ints = parseIntArray(text);
        if (ints == null) return null;
        short[] shorts = new short[ints.length];
        for (int i = 0; i < ints.length; i++) shorts[i] = (short) ints[i];
        return shorts;
    }

    private int parseIntSafe(String text, int def) {
        try { return Integer.parseInt(text.trim()); } catch (Exception e) { return def; }
    }

    /**
     * Clears the editor panel (used after deleting an NPC).
     */
    public void clear() {
        this.currentDef = null;
        idField.setText("");
        nameField.setText("");
        combatLevelSpinner.getValueFactory().setValue(-1);
        sizeSpinner.getValueFactory().setValue(1);
        widthScaleSpinner.getValueFactory().setValue(128);
        heightScaleSpinner.getValueFactory().setValue(128);
        headIconSpinner.getValueFactory().setValue(-1);
        ambientSpinner.getValueFactory().setValue(0);
        contrastSpinner.getValueFactory().setValue(0);
        walkMaskSpinner.getValueFactory().setValue(0);
        respawnDirSpinner.getValueFactory().setValue(7);
        visibleOnMinimapCB.setSelected(true);
        isClickableCB.setSelected(true);
        invisibleCB.setSelected(false);
        hasRenderPriorityCB.setSelected(false);
        renderEmoteField.setText("");
        modelIdsArea.setText("");
        chatHeadIdsArea.setText("");
        originalColorsArea.setText("");
        modifiedColorsArea.setText("");
        originalTexturesArea.setText("");
        modifiedTexturesArea.setText("");
        for (TextField f : optionFields) f.setText("");
        varBitField.setText("");
        settingIdField.setText("");
        morphismIdsArea.setText("");
        clientScriptsArea.setText("");
        statusLabel.setText("No NPC loaded");
    }

    /**
     * Returns the NPC definition currently being edited.
     */
    public NPCDefinition getCurrentDef() {
        return currentDef;
    }
}