package org.kittykat.cat65.settings;

import javafx.util.StringConverter;

public enum LcdFont {
    HD44780_A00,
    HD44780_A02;

    public static final StringConverter<LcdFont> stringConverter = new StringConverter<>() {
        @Override
        public String toString(LcdFont object) {
            return object.toString().replaceAll("_", " ");
        }
        @Override
        public LcdFont fromString(String string) {
            return LcdFont.valueOf(string.strip().replaceAll(" ", "_"));
        }
    };
}
