package org.kittykat.cat65.settings;

import javafx.scene.paint.Color;
import javafx.util.StringConverter;

public enum LcdType {
    Blue_LCD (Color.rgb(0x00, 0x51, 0xd5), Color.rgb(0xc8, 0xeb, 0xff)),
    Green_LCD(Color.rgb(0xc3, 0xfc, 0x07), Color.rgb(0x00, 0x28, 0x00)),
    Red_LCD  (Color.rgb(0x7d, 0x06, 0x08), Color.rgb(0xff, 0xad, 0x84));

    public final Color backlightColor;
    public final Color textColor;

    LcdType(Color backlightColor, Color textColor) {
        this.backlightColor = backlightColor;
        this.textColor = textColor;
    }

    public static final StringConverter<LcdType> stringConverter = new StringConverter<>() {
        @Override
        public String toString(LcdType object) {
            return object.toString().replaceAll("_", " ");
        }
        @Override
        public LcdType fromString(String string) {
            return LcdType.valueOf(string.strip().replaceAll(" ", "_"));
        }
    };
}
