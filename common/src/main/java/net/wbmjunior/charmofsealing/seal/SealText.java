package net.wbmjunior.charmofsealing.seal;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.wbmjunior.charmofsealing.data.SealEntry;

import java.math.BigDecimal;
import java.math.MathContext;

/** Plain-words text for seals, shared by the charm's tooltip and its screen. */
public final class SealText {
    private SealText() {}

    /** A number with up to six significant digits and no trailing zeros: 0.1, 20, 0.075. */
    public static String number(double v) {
        if (!Double.isFinite(v)) return String.valueOf(v);
        return BigDecimal.valueOf(v).round(new MathContext(6)).stripTrailingZeros().toPlainString();
    }

    /** A percentage of a ratio: 0.5 becomes "50". */
    public static String percent(double ratio) {
        return number(ratio * 100.0);
    }

    /** The stat's name in the player's language, or a readable form of its id when no mod adds it. */
    public static Component statName(ResourceLocation id) {
        return AttributeCatalog.byId(id)
                .<Component>map(AttributeCatalog.Entry::displayName)
                .orElseGet(() -> Component.literal(AttributeCatalog.readableName(id)));
    }

    /** What a seal does, in a few words: "at most 0.1", "at most 50% of normal", "blocked", "between 2 and 8". */
    public static Component rule(SealEntry seal, boolean isBoolean) {
        if (isBoolean && seal.ceiling().isPresent()) return Component.translatable("charmofsealing.rule.blocked");
        MutableComponent out = null;
        if (seal.ratio().isPresent()) {
            out = Component.translatable("charmofsealing.rule.percent", percent(seal.ratio().get()));
        }
        if (seal.ceiling().isPresent()) {
            if (out == null && seal.floor().isPresent()) {
                return Component.translatable("charmofsealing.rule.between", number(seal.floor().get()), number(seal.ceiling().get()));
            }
            Component cap = Component.translatable("charmofsealing.rule.at_most", number(seal.ceiling().get()));
            out = out == null ? cap.copy() : Component.translatable("charmofsealing.rule.and", out, cap);
        }
        if (seal.floor().isPresent()) {
            Component floor = Component.translatable("charmofsealing.rule.at_least", number(seal.floor().get()));
            out = out == null ? floor.copy() : Component.translatable("charmofsealing.rule.and", out, floor);
        }
        return out == null ? Component.translatable("charmofsealing.rule.none") : out;
    }

    /** One line: "Movement Speed: at most 0.1". */
    public static Component line(ResourceLocation id, SealEntry seal) {
        boolean isBoolean = AttributeCatalog.byId(id).map(AttributeCatalog.Entry::isBoolean).orElse(false);
        return Component.translatable("charmofsealing.rule.line", statName(id), rule(seal, isBoolean));
    }
}
