package client.boundary;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Parent;
import javafx.scene.control.ListView;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A list with check boxes, so IDs are chosen and not typed. A refresh keeps the checked items. */
public class CheckList {

    private final ListView<Integer> list = new ListView<>();
    private final Map<Integer, String> labels = new LinkedHashMap<>();
    private final Map<Integer, BooleanProperty> checked = new HashMap<>();

    public CheckList(double height) {
        list.setPrefHeight(height);
        list.setMinHeight(height);
        list.setCellFactory(CheckBoxListCell.forListView(
                id -> checked.computeIfAbsent(id, key -> new SimpleBooleanProperty()),
                new StringConverter<>() {
                    @Override
                    public String toString(Integer id) {
                        return id == null ? "" : labels.getOrDefault(id, "");
                    }

                    @Override
                    public Integer fromString(String text) {
                        throw new UnsupportedOperationException();
                    }
                }));
    }

    public Parent getRoot() {
        return list;
    }

    // items: ID -> text.
    public void setItems(Map<Integer, String> items) {
        labels.clear();
        labels.putAll(items);
        checked.keySet().retainAll(items.keySet());
        list.getItems().setAll(new ArrayList<>(items.keySet()));
    }

    public List<Integer> getChecked() {
        return list.getItems().stream()
                .filter(id -> checked.containsKey(id) && checked.get(id).get()).toList();
    }

    public void setChecked(Collection<Integer> ids) {
        for (Integer id : list.getItems()) {
            checked.computeIfAbsent(id, key -> new SimpleBooleanProperty()).set(ids.contains(id));
        }
    }
}
