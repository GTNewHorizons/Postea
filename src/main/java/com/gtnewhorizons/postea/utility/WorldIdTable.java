package com.gtnewhorizons.postea.utility;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;

import javax.annotation.Nullable;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.gtnewhorizons.postea.Postea;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;

/// Every namespaced block and item name whose content was missing when a world loaded, with every id it held,
/// oldest first.
///
/// FML drops a missing name from `level.dat` on the first save after its content disappears, so this table keeps
/// the name for transformers keyed on it. Persisted as `<world>/postea/known-ids.json`:
///
/// ```json
/// { "version": 1, "blocks": { "mod:block": [300, 301] }, "items": { "mod:item": [4200] } }
/// ```
public final class WorldIdTable {

    static final String FILE_NAME = "known-ids.json";
    /// FML prefixes block names with this character in a saved id map, and item names with U+0002.
    static final char BLOCK_PREFIX = 1;
    private static final int FORMAT_VERSION = 1;

    private final Map<String, IntList> blocks = new TreeMap<>();
    private final Map<String, IntList> items = new TreeMap<>();

    /// Loads `file`, or an empty table if it is absent. Returns null, after logging why, for a file that cannot be read
    /// or parsed, or has another format version.
    public static @Nullable WorldIdTable load(File file) {
        if (!file.exists()) return new WorldIdTable();
        try {
            JsonObject root = new JsonParser()
                .parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8))
                .getAsJsonObject();
            int version = root.get("version")
                .getAsInt();
            if (version == FORMAT_VERSION) {
                WorldIdTable table = new WorldIdTable();
                read(root.getAsJsonObject("blocks"), table.blocks);
                read(root.getAsJsonObject("items"), table.items);
                return table;
            }
            Postea.LOG.error("The retired id table " + file + " has unsupported format version " + version + ".");
        } catch (IOException | RuntimeException e) {
            Postea.LOG.error("Cannot read the retired id table " + file + ".", e);
        }
        return null;
    }

    private static void read(JsonObject object, Map<String, IntList> into) {
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            IntList ids = new IntArrayList();
            for (JsonElement id : entry.getValue()
                .getAsJsonArray()) {
                ids.add(id.getAsInt());
            }
            into.put(entry.getKey(), ids);
        }
    }

    /// Writes the table through a temporary file so a crash mid-write never truncates it.
    public void save(File file) {
        JsonObject root = new JsonObject();
        root.addProperty("version", FORMAT_VERSION);
        root.add("blocks", write(blocks));
        root.add("items", write(items));
        File temp = new File(file.getPath() + ".tmp");
        try {
            Files.createDirectories(
                file.toPath()
                    .getParent());
            Files.write(
                temp.toPath(),
                new GsonBuilder().create()
                    .toJson(root)
                    .getBytes(StandardCharsets.UTF_8));
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write the retired id table " + file, e);
        }
    }

    private static JsonObject write(Map<String, IntList> from) {
        JsonObject object = new JsonObject();
        for (Map.Entry<String, IntList> entry : from.entrySet()) {
            JsonArray ids = new JsonArray();
            for (int id : entry.getValue()) {
                ids.add(new JsonPrimitive(id));
            }
            object.add(entry.getKey(), ids);
        }
        return object;
    }

    /// Records entries of a world's saved name-to-id map, whose names carry FML's block and item prefixes
    /// (see [#BLOCK_PREFIX]). Returns whether any pair was new.
    public boolean merge(Map<String, Integer> dataList) {
        boolean changed = false;
        for (Map.Entry<String, Integer> entry : dataList.entrySet()) {
            String prefixed = entry.getKey();
            Map<String, IntList> into = prefixed.charAt(0) == BLOCK_PREFIX ? blocks : items;
            IntList ids = into.computeIfAbsent(prefixed.substring(1), name -> new IntArrayList());
            if (!ids.contains((int) entry.getValue())) {
                ids.add((int) entry.getValue());
                changed = true;
            }
        }
        return changed;
    }

    public IntList blockIds(String name) {
        return blocks.getOrDefault(name, IntLists.EMPTY_LIST);
    }

    public IntList itemIds(String name) {
        return items.getOrDefault(name, IntLists.EMPTY_LIST);
    }
}
