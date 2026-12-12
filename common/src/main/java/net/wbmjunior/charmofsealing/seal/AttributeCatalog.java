package net.wbmjunior.charmofsealing.seal;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.wbmjunior.charmofsealing.data.AttributeIds;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.config.SealRules;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The attributes a player can seal: every registered attribute the player has, minus a few that make no
 * sense and the ones the server's config lists as unsealable.
 */
public final class AttributeCatalog {
    private static final Set<String> DENY = Set.of("minecraft:follow_range", "minecraft:spawn_reinforcements", "minecraft:flying_speed");

    private AttributeCatalog() {}

    public static List<Entry> forPlayer(Player player) {
        SealRules rules = SealRules.of(player);
        List<Entry> out = new ArrayList<>();
        BuiltInRegistries.ATTRIBUTE.holders().forEach(holder -> {
            ResourceLocation id = AttributeIds.of(holder);
            if (DENY.contains(id.toString()) || !rules.canSeal(id)) return;
            if (player.getAttribute(holder) == null) return;
            out.add(new Entry(holder, id, categorize(id, isBoolean(holder.value()))));
        });
        out.sort(Comparator.<Entry, Integer>comparing(e -> e.category().ordinal()).thenComparing(e -> e.id().toString()));
        return out;
    }

    /** The stat with this id, if the game knows it. */
    public static Optional<Entry> byId(ResourceLocation id) {
        return AttributeIds.lookup(id)
                .map(holder -> new Entry(holder, id, categorize(id, isBoolean(holder.value()))));
    }

    public static SealCategory categorize(ResourceLocation id) {
        return categorize(id, false);
    }

    public static SealCategory categorize(ResourceLocation id, boolean isBoolean) {
        String path = id.getPath().toLowerCase(Locale.ROOT);
        String ns = id.getNamespace();
        if (isBoolean || contains(path, "flight", "fall_flying", "elytra", "creative")) {
            return SealCategory.ABILITIES;
        }
        if (contains(path, "health", "armor", "absorption", "resist", "toughness", "burning_time", "fall_damage",
                "safe_fall", "oxygen", "life_steal", "healing", "overheal", "ghost", "dodge", "regen")) {
            return SealCategory.HEALTH;
        }
        if (ns.contains("spell") || contains(path, "mana", "spell", "magic", "cast_time", "cooldown")) {
            return SealCategory.MAGIC;
        }
        if (contains(path, "mining", "block_break", "reach", "interaction_range", "dig")) {
            return SealCategory.MINING;
        }
        if (contains(path, "attack", "damage", "crit", "pierce", "shred", "arrow", "draw_speed", "projectile", "sweeping")) {
            return SealCategory.COMBAT;
        }
        if (contains(path, "movement", "speed", "swim", "step_height", "jump", "gravity", "flying", "sneaking",
                "friction", "air_drag", "bounciness")) {
            return SealCategory.MOVEMENT;
        }
        return SealCategory.OTHER;
    }

    private static boolean contains(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static boolean isBoolean(Attribute attribute) {
        return attribute.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("boolean");
    }

    /** A plain-words name for a stat the game doesn't know, made from its id: "swim_speed" becomes "Swim Speed". */
    public static String readableName(ResourceLocation id) {
        return words(id.getPath());
    }

    private static String words(String text) {
        StringBuilder sb = new StringBuilder();
        boolean upper = true;
        for (char c : text.replace('.', ' ').replace('/', ' ').replace('-', ' ').toCharArray()) {
            if (c == '_' || c == ' ') {
                sb.append(' ');
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString().trim();
    }

    private static final ThreadLocal<DecimalFormat> FORMAT =
            ThreadLocal.withInitial(() -> new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    public record Entry(Holder<Attribute> holder, ResourceLocation id, SealCategory category) {
        public Component displayName() {
            return Component.translatable(holder.value().getDescriptionId());
        }

        /**
         * One short sentence about what the stat does. Known stats have their own line in the language
         * file; others get a line for their group and the mod that adds them.
         */
        public Component description() {
            String key = "charmofsealing.stat." + id.getNamespace() + "." + id.getPath().replace('/', '.');
            if (Language.getInstance().has(key)) return Component.translatable(key);
            if (isBoolean()) return Component.translatable("charmofsealing.stat.fallback.ability", modName(id.getNamespace()));
            return Component.translatable("charmofsealing.stat.fallback", category.label(), modName(id.getNamespace()));
        }

        /** The value as the game shows it. NeoForge knows how each attribute likes to be shown; otherwise a plain number. */
        public Component formatted(double value) {
            if (CharmOfSealing.platform != null) {
                var shown = CharmOfSealing.platform.formatAttribute(holder.value(), value);
                if (shown.isPresent()) return shown.get();
            }
            return Component.literal(FORMAT.get().format(value));
        }

        public boolean isBoolean() {
            return AttributeCatalog.isBoolean(holder.value());
        }

        public double min() {
            return holder.value() instanceof RangedAttribute r ? r.getMinValue() : -Double.MAX_VALUE;
        }

        public double max() {
            return holder.value() instanceof RangedAttribute r ? r.getMaxValue() : Double.MAX_VALUE;
        }
    }

    /** The mod's display name for a namespace, or the namespace itself. */
    public static String modName(String namespace) {
        if (namespace.equals(ResourceLocation.DEFAULT_NAMESPACE)) return "Minecraft";
        if (CharmOfSealing.platform != null) {
            Optional<String> name = CharmOfSealing.platform.modName(namespace);
            if (name.isPresent()) return name.get();
        }
        return words(namespace);
    }
}
