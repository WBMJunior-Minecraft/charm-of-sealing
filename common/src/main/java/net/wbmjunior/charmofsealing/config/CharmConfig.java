package net.wbmjunior.charmofsealing.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;
import net.wbmjunior.charmofsealing.CharmOfSealing;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The config file, config/charmofsealing.json. It's written with every setting and its default the first
 * time the game starts, and again whenever a newer version adds settings, so everything there is to change
 * is in the file. {@code /charmofsealing reload} rereads it on a running server.
 *
 * <p>The top-level settings belong to the server and are checked there; players get a copy so the charm's
 * screen can show the same rules. The {@code client} section only changes how the screen looks on the
 * machine that reads it.
 */
public final class CharmConfig {
    public static final String FILE_NAME = "charmofsealing.json";
    public static final String WORKS_ANYWHERE = "anywhere";
    public static final String WORKS_CHARM_SLOT = "charm_slot";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Path file;
    private static volatile CharmConfig current = new CharmConfig();

    // The fields below are the file's contents. Gson fills them in and leaves the defaults for missing ones.
    /**
     * Where a switched-on charm works. "anywhere": anywhere in the inventory, the off hand or a Curios charm
     * slot. "charm_slot": only in the Curios charm slot; without Curios, only in the off hand.
     */
    public String charmWorksFrom = WORKS_ANYWHERE;
    /** Whether players may set floors ("never lower than") as well as ceilings. */
    public boolean allowFloors = false;
    /** Stat ids that can't be sealed, like "minecraft:max_health". */
    public List<String> unsealableStats = new ArrayList<>();
    public Client client = new Client();

    public static final class Client {
        /** Show stat ids like minecraft:movement_speed in the charm's screen. */
        public boolean showStatIds = false;
    }

    public static CharmConfig get() {
        return current;
    }

    /** Called once by the loader module when the mod loads, with the config folder. */
    public static void init(Path configDir) {
        file = configDir.resolve(FILE_NAME);
        reload();
    }

    /** Rereads the file, fills in anything missing and, if all of it made sense, writes it back. Returns a problem to report, or null. */
    public static String reload() {
        if (file == null) return "The config folder isn't known yet";
        CharmConfig loaded = read();
        if (loaded == null) {
            // Leave a file with a typo alone, so the edits in it aren't lost, and keep the settings in use.
            return FILE_NAME + " isn't valid JSON, so the previous settings stay in use; see the log";
        }
        String problem = loaded.fix();
        current = loaded;
        // With a typo in a value, leave the file alone too: writing it back would delete what was typed.
        if (problem == null) write(loaded);
        return problem;
    }

    /** Rereads only the client section, without writing the file. The charm's screen calls this when it opens. */
    public static void refreshClient() {
        if (file == null || !Files.exists(file)) return;
        CharmConfig loaded = read();
        if (loaded == null) return;
        loaded.fix();
        CharmConfig copy = current.copy();
        copy.client = loaded.client;
        current = copy;
    }

    public static Path file() {
        return file;
    }

    /** Replaces the settings without touching the file. Only the self-test uses this. */
    public static void setForTest(CharmConfig config) {
        config.fix();
        current = config;
    }

    /** The server's rules as players get them. */
    public SealRules rules() {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        for (String s : unsealableStats) {
            ResourceLocation id = ResourceLocation.tryParse(s);
            if (id != null) ids.add(id);
        }
        return new SealRules(WORKS_CHARM_SLOT.equals(charmWorksFrom), allowFloors, ids);
    }

    public CharmConfig copy() {
        CharmConfig c = new CharmConfig();
        c.charmWorksFrom = charmWorksFrom;
        c.allowFloors = allowFloors;
        c.unsealableStats = new ArrayList<>(unsealableStats);
        c.client = new Client();
        c.client.showStatIds = client.showStatIds;
        return c;
    }

    /** Puts back defaults for missing values and reports values it doesn't know. */
    private String fix() {
        List<String> problems = new ArrayList<>();
        if (client == null) client = new Client();
        if (unsealableStats == null) unsealableStats = new ArrayList<>();
        String where = charmWorksFrom == null ? "" : charmWorksFrom.trim().toLowerCase(Locale.ROOT);
        if (!where.equals(WORKS_ANYWHERE) && !where.equals(WORKS_CHARM_SLOT)) {
            if (charmWorksFrom != null) problems.add("charmWorksFrom must be \"anywhere\" or \"charm_slot\", not \"" + charmWorksFrom + "\"");
            where = WORKS_ANYWHERE;
        }
        charmWorksFrom = where;
        List<String> stats = new ArrayList<>();
        for (String s : unsealableStats) {
            if (s == null || s.isBlank()) continue;
            String trimmed = s.trim().toLowerCase(Locale.ROOT);
            if (ResourceLocation.tryParse(trimmed) == null) {
                problems.add("\"" + s + "\" in unsealableStats isn't a stat id");
                continue;
            }
            if (!trimmed.contains(":")) trimmed = "minecraft:" + trimmed;
            if (!stats.contains(trimmed)) stats.add(trimmed);
        }
        unsealableStats = stats;
        if (problems.isEmpty()) return null;
        String problem = String.join("; ", problems);
        CharmOfSealing.LOG.warn("Problems in {}: {}", FILE_NAME, problem);
        return problem;
    }

    /** The file's settings, defaults if there's no file yet, or null if it can't be read. */
    private static CharmConfig read() {
        if (file == null || !Files.exists(file)) return new CharmConfig();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            CharmConfig value = GSON.fromJson(reader, CharmConfig.class);
            return value == null ? new CharmConfig() : value;
        } catch (IOException | JsonParseException e) {
            CharmOfSealing.LOG.error("Could not read {}", file, e);
            return null;
        }
    }

    /** Writes through a temp file, so a crash can't leave half a file. */
    private static void write(CharmConfig value) {
        if (file == null) return;
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                GSON.toJson(value, writer);
            }
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            CharmOfSealing.LOG.error("Could not write {}", file, e);
        }
    }
}
