package org.kittykat.cat65.window;

import javafx.beans.value.ChangeListener;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.effect.Blend;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.ColorInput;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.kittykat.cat65.EmuHelper;
import org.kittykat.cat65.core.ConfigManager;
import org.kittykat.cat65.core.MainManager;
import org.kittykat.cat65.core.extraChips.LCD;
import org.kittykat.cat65.core.extraChips.LcdMode;
import org.kittykat.cat65.settings.LcdType;

import static org.kittykat.cat65.core.extraChips.LCD.TOTAL_CHAR_COUNT;
import static org.kittykat.cat65.core.extraChips.LCD.LINE_COUNT;
import static org.kittykat.cat65.core.extraChips.LCD.CHARS_PER_LINE;
import static org.kittykat.cat65.core.extraChips.LCD.VISIBLE_CHARS_PER_LINE;

public class LCDWindowController extends WindowController {
    private static final double LCD_PADDING = 8d;
    private static final int CHAR_SCALE = 2;
    private static final int CHAR_SPACING = 1;
    private static final int CHAR_X_OFFSET = 30;
    private static final int CHAR_Y_OFFSET = 37;
    private static final int CHAR_COUNT = VISIBLE_CHARS_PER_LINE * LINE_COUNT;
    private static final int SEGMENT_WIDTH  = 5;
    private static final int SEGMENT_HEIGHT = 8;

    private final LCD lcd;

    private final ChangeListener<LcdType> lcdTypeListener;
    private final Blend backlightBlend = new Blend(BlendMode.SRC_ATOP);

    private final ImageView[] imageViews = new ImageView[CHAR_COUNT];
    private final WritableImage[] charImages = new WritableImage[CHAR_COUNT];

    private final double width;
    private final double height;
    private int scale = 1;

    @FXML private VBox lcdContainer;
    @FXML private ImageView lcd_pcb;
    @FXML private ImageView lcd_screen;
    @FXML private ImageView lcd_backlight;
    @FXML private Pane charContainer;

    public LCDWindowController(LCD lcd) {
        super("1602A LCD", "lcd");
        this.lcd = lcd;

        lcd_pcb.setImage(EmuHelper.loadImage("lcd/pcb"));
        lcd_screen.setImage(EmuHelper.loadImage("lcd/screen"));
        Image backlight = EmuHelper.loadImage("lcd/backlight");
        lcd_backlight.setImage(backlight);

        width = backlight.getWidth();
        height = backlight.getHeight();

        lcdTypeListener = (obs, oldValue, newValue) -> updateType(newValue);
        ConfigManager.lcdTypeProperty.addListener(lcdTypeListener);
        lcd_backlight.setEffect(backlightBlend);

        ChangeListener<Number> sizeListener = (obs, oldVal, newVal) -> updateLcdLayout();
        lcdContainer.widthProperty().addListener(sizeListener);
        lcdContainer.heightProperty().addListener(sizeListener);
        setupImageViews();
        updateLcdLayout();
    }

    private void setupImageViews() {
        ObservableList<Node> children = charContainer.getChildren();
        for (int i = 0; i < imageViews.length; i++) {
            ImageView view = new ImageView();
            view.setManaged(false);
            imageViews[i] = view;
            children.add(view);
        }
    }

    private void updateType(LcdType type) {
        backlightBlend.setTopInput(new ColorInput(0, 0, scale * width, scale * height, type.backlightColor));
        updateAll();
    }
    private void updateLcdLayout() {
        double availableWidth  = lcdContainer.getWidth()  - (2 * LCD_PADDING);
        double availableHeight = lcdContainer.getHeight() - (2 * LCD_PADDING);

        int scale = Math.max(1, (int) Math.floor(Math.min(availableWidth / width, availableHeight / height)));

        double width = this.width * scale;
        double height = this.height * scale;
        if (scale != this.scale) {
            this.scale = scale;

            resizeChars();
            updateType(ConfigManager.lcdTypeProperty.get());

            lcd_pcb.setImage(EmuHelper.loadImage("lcd/pcb", width, height));
            lcd_screen.setImage(EmuHelper.loadImage("lcd/screen", width, height));
            lcd_backlight.setImage(EmuHelper.loadImage("lcd/backlight", width, height));
        }
        double x = LCD_PADDING + Math.max(0, (availableWidth - width) / 2);
        double y = LCD_PADDING + Math.max(0, (availableHeight - height) / 2);
        updateImageLayout(lcd_pcb, x, y);
        updateImageLayout(lcd_screen, x, y);
        updateImageLayout(lcd_backlight, x, y);
        updateCharLayout(x, y);
    }
    private void updateCharLayout(double x, double y) {
        x += CHAR_X_OFFSET * scale;
        y += CHAR_Y_OFFSET * scale;
        for (int l = 0; l < LINE_COUNT; l++) {
            double dy = l * (SEGMENT_HEIGHT + CHAR_SPACING) * CHAR_SCALE * scale;
            for (int i = 0; i < VISIBLE_CHARS_PER_LINE; i++) {
                double dx = i * (SEGMENT_WIDTH + CHAR_SPACING) * CHAR_SCALE * scale;
                ImageView view = imageViews[VISIBLE_CHARS_PER_LINE * l + i];
                updateImageLayout(view, x + dx, y + dy);
            }
        }
    }
    private void updateImageLayout(ImageView node, double x, double y) {
        node.setLayoutX(x);
        node.setLayoutY(y);
    }

    private void resizeChars() {
        for (int i = 0; i < charImages.length; i++) {
            WritableImage image = new WritableImage(CHAR_SCALE * SEGMENT_WIDTH * scale, CHAR_SCALE * SEGMENT_HEIGHT * scale);
            charImages[i] = image;
            imageViews[i].setImage(image);
        }
    }
    public void updateAll() {
        for (int l = 0; l < LINE_COUNT; l++) {
            for (int i = 0; i < VISIBLE_CHARS_PER_LINE; i++) {
                updateChar(l, i);
            }
        }
    }
    /*
    public void updateChar(int line, int i) {
        PixelWriter writer = charImages[(VISIBLE_CHARS_PER_LINE * line) + i].getPixelWriter();
        LcdMode mode = lcd.getMode();
        boolean bigFont  = (mode == LcdMode.BigFont);
        boolean twoLines = (mode == LcdMode.TwoLines);

        char c;
        if ((line > 0) && bigFont) c = lcd.getDisplayChar(0, i);
        else c = lcd.getDisplayChar(line, i);

        boolean isCursorPos = false;
        int cursorLine = bigFont ? 2 : 7;
        int cursorX = lcd.getCursorAddress();
        int cursorY = bigFont ? 1 : 0;
        if (twoLines && (cursorX >= 0x40)) {
            cursorX -= 0x40;
            cursorY = 1;
        }
        int wrap = twoLines ? CHARS_PER_LINE : TOTAL_CHAR_COUNT;
        if (cursorX < wrap) {
            cursorX = (cursorX - lcd.getShiftOffset() + wrap) % wrap;
            isCursorPos = (line == cursorY) && (i == cursorX);
        }
        boolean blink = lcd.getBlinkState();
        if (bigFont) {
            blink &= (i == cursorX);
        } else {
            blink &= isCursorPos;
        }

        int baseAddress;
        boolean fromRam = false;
        boolean blank = !lcd.isDisplayOn();
        int height = SEGMENT_HEIGHT;
        if (c < 0x10) {
            fromRam = true;
            baseAddress = (c & (bigFont ? 0x06 : 0x07)) << 3;
        } else {
            baseAddress = (c << 4);
        }
        if (line > 0) {
            switch (mode) {
                case OneLine -> blank = true;
                case BigFont -> {
                    height = 2;
                    baseAddress += 8;
                }
            }
        }

        int data;
        Color textColor = ConfigManager.lcdTypeProperty.get().textColor;
        for (int l = 0; l < SEGMENT_HEIGHT; l++) {
            if (blank || (l >= height)) {
                data = 0x00;
            } else {
                if (blink) {
                    data = 0x1f;
                } else {
                    data = fromRam ? lcd.readCgRam(baseAddress + l) : lcd.readCgRom(baseAddress + l);
                }
            }
            if (lcd.isCursorOn() && isCursorPos && (l == cursorLine)) data = 0x1f;

            for (int j = 0; j < SEGMENT_WIDTH; j++) {
                writePixel(writer, CHAR_SCALE * j * scale, CHAR_SCALE * l * scale, ((data & 0b0001_0000) != 0) ? textColor : Color.TRANSPARENT);
                data <<= 1;
            }
        }
    } */

    public void updateChar(int line, int i) {
        int index = VISIBLE_CHARS_PER_LINE * line + i;
        PixelWriter writer = charImages[index].getPixelWriter();

        LcdMode mode = lcd.getMode();
        boolean bigFont = mode == LcdMode.BigFont;

        char character = getChar(line, i, bigFont);
        CursorPos cursor = getCursorPos(mode, bigFont);

        boolean cursorAtCell = (line == cursor.line() && i == cursor.column());
        boolean blinking = lcd.getBlinkState() && (bigFont ? i == cursor.column() : cursorAtCell);

        // Determine the character's glyph data.
        boolean fromRam = (character < 0x10);
        int baseAddress = fromRam ? ((character & (bigFont ? 0x06 : 0x07)) << 3) : (character << 4);

        int height = SEGMENT_HEIGHT;
        boolean blank = !lcd.isDisplayOn();

        // Handle the different display modes.
        if (line > 0) {
            switch (mode) {
                case OneLine -> blank = true;
                case BigFont -> {
                    height = 2;
                    baseAddress += 8;
                }
            }
        }
        Color textColor = ConfigManager.lcdTypeProperty.get().textColor;

        // Draw the character.
        for (int row = 0; row < SEGMENT_HEIGHT; row++) {
            int data = getCharRow(baseAddress, row, height, fromRam, blank, blinking);
            if (lcd.isCursorOn() && cursorAtCell && (row == (bigFont ? 2 : 7))) {
                data = 0x1f;
            }
            drawCharRow(writer, row, data, textColor);
        }
    }
    private char getChar(int line, int i, boolean bigFont) {
        if (bigFont && (line > 0)) {
            return lcd.getDisplayChar(0, i);
        }
        return lcd.getDisplayChar(line, i);
    }
    private CursorPos getCursorPos(LcdMode mode, boolean bigFont) {
        boolean twoLines = mode == LcdMode.TwoLines;
        int column = lcd.getCursorAddress();
        int line = bigFont ? 1 : 0;

        if (twoLines && column >= 0x40) {
            column -= 0x40;
            line = 1;
        }
        int wrap = twoLines ? CHARS_PER_LINE : TOTAL_CHAR_COUNT;
        if (column < 0 || column >= wrap) {
            return new CursorPos(-1, line);
        }
        column = Math.floorMod(column - lcd.getShiftOffset(), wrap);
        return new CursorPos(column, line);
    }
    private int getCharRow(int baseAddress, int row, int height, boolean fromRam, boolean blank, boolean blinking) {
        if (blank || (row >= height)) {
            return 0x00;
        }
        if (blinking) {
            return 0x1f;
        }
        return (fromRam ? lcd.readCgRam(baseAddress + row) : lcd.readCgRom(baseAddress + row)) & 0xff;
    }
    private void drawCharRow(PixelWriter writer, int row, int data, Color textColor) {
        for (int column = 0; column < SEGMENT_WIDTH; column++) {
            boolean lit = (data & 0b0001_0000) != 0;
            writePixel(writer, CHAR_SCALE * column * scale, CHAR_SCALE * row * scale, lit ? textColor : Color.TRANSPARENT);
            data <<= 1;
        }
    }
    private void writePixel(PixelWriter writer, int x, int y, Color color) {
        for (int dy = 0; dy < (CHAR_SCALE * scale); dy++) {
            for (int dx = 0; dx < (CHAR_SCALE * scale); dx++) {
                writer.setColor(x + dx, y + dy, color);
            }
        }
    }

    @FXML
    private void openConfig() {
        MainManager.mainWindowController.openWindow(new ConfigWindowController("general"));
    }

    @Override
    public void updateWindow() {
        updateAll();
    }

    @Override
    public void onClose() {
        super.onClose();
        ConfigManager.lcdTypeProperty.removeListener(lcdTypeListener);
    }

    private record CursorPos(int column, int line) {}
}
