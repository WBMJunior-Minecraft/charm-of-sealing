package net.wbmjunior.charmofsealing.seal;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.wbmjunior.charmofsealing.CharmOfSealing;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The attributes a player can seal: every registered attribute the player has, minus a few that make no sense. */
public final class AttributeCatalog {
    private static final Set<String> DENY = Set.of("minecraft:follow_range", "minecraft:spawn_reinforcements", "minecraft:flying_speed");

    private AttributeCatalog() {}

    public static List<Entry> forPlayer(Player player) {
        List<Entry> out = new ArrayList<>();
        BuiltInRegistries.ATTRIBUTE.listElements().forEach(holder -> {
            Identifier id = holder.key().identifier();
            if (DENY.contains(id.toString())) return;
            if (player.getAttribute(holder) == null) return;
            out.add(new Entry(holder, id, categorize(id)));
        });
        out.sort(Comparator.<Entry, Integer>comparing(e -> e.category().ordinal()).thenComparing(e -> e.id().toString()));
        return out;
    }

    public static SealCategory categorize(Identifier id) {
        String path = id.getPath().toLowerCase(Locale.ROOT);
        String ns = id.getNamespace();
        if (contains(path, "health", "armor", "absorption", "resist", "knockback_resistance", "toughness", "burning_time",
                "fall_damage", "oxygen", "life_steal", "healing", "overheal", "ghost", "dodge")) {
            return SealCategory.SURVIVABILITY;
        }
        if (contains(path, "attack", "damage", "crit", "pierce", "shred", "arrow", "draw_speed", "projectile")) {
            return SealCategory.OFFENSE;
        }
        if (contains(path, "movement", "speed", "swim", "step_height", "jump", "gravity", "flight", "flying", "sneaking")) {
            return SealCategory.MOVEMENT;
        }
        if (ns.contains("spellbook") || ns.contains("spell") || contains(path, "mana", "spell", "magic", "cast_time", "cooldown")) {
            return SealCategory.MAGIC;
        }
        if (contains(path, "luck", "mining", "block_break", "reach", "interaction_range", "experience", "nametag")) {
            return SealCategory.UTILITY;
        }
        return SealCategory.OTHER;
    }

    private static boolean contains(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static final ThreadLocal<DecimalFormat> FORMAT =
            ThreadLocal.withInitial(() -> new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    public record Entry(Holder<Attribute> holder, Identifier id, SealCategory category) {
        public Component displayName() {
            return Component.translatable(holder.value().getDescriptionId());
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
            return holder.value().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("boolean");
        }

        public double min() {
            return holder.value() instanceof RangedAttribute r ? r.getMinValue() : -Double.MAX_VALUE;
        }

        public double max() {
            return holder.value() instanceof RangedAttribute r ? r.getMaxValue() : Double.MAX_VALUE;
        }
    }
}
