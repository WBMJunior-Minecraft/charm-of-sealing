package net.wbmjunior.charmofsealing.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A text box that only accepts text matching a filter. The game's text box lost its own filter, so
 * an edit that breaks the filter is undone right after it happens, before anyone hears of it.
 */
final class FilteredEditBox extends EditBox {
    private Predicate<String> filter = s -> true;
    private Consumer<String> responder = s -> {};
    private String accepted = "";
    private int cursorBefore;
    private boolean reverting;

    FilteredEditBox(Font font, int x, int y, int width, int height, Component message) {
        super(font, x, y, width, height, message);
        super.setResponder(this::changed);
    }

    void setInputFilter(Predicate<String> filter) {
        this.filter = filter;
    }

    void setFilteredResponder(Consumer<String> responder) {
        this.responder = responder;
    }

    @Override
    public void setValue(String value) {
        accepted = value;
        super.setValue(value);
    }

    @Override
    public void insertText(String text) {
        cursorBefore = getCursorPosition();
        super.insertText(text);
    }

    @Override
    public void deleteChars(int count) {
        cursorBefore = getCursorPosition();
        super.deleteChars(count);
    }

    private void changed(String value) {
        if (reverting) return;
        if (!filter.test(value)) {
            reverting = true;
            try {
                super.setValue(accepted);
                int cursor = Math.min(cursorBefore, accepted.length());
                setCursorPosition(cursor);
                setHighlightPos(cursor);
            } finally {
                reverting = false;
            }
            return;
        }
        accepted = value;
        responder.accept(value);
    }
}
