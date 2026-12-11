package org.kittykat.cat65.core.extraChips;

import org.kittykat.cat65.EmuHelper;
import org.kittykat.cat65.core.ConfigManager;
import org.kittykat.cat65.settings.LcdFont;

import java.security.InvalidParameterException;
import java.util.Arrays;

public class LCD {
    public static final int TOTAL_CHAR_COUNT = 80;
    public static final int LINE_COUNT = 2;
    public static final int CHARS_PER_LINE = TOTAL_CHAR_COUNT / LINE_COUNT;
    public static final int VISIBLE_CHARS_PER_LINE = 16;

    // at 10MHz update speed
    private static final int BUSY_37uS      =     370;
    private static final int BUSY_1520uS    =   15200;
    private static final int BLINK_INTERVAL = 4096000;

    public static final byte[] cgRom = new byte[0x1000];
    static {
        ConfigManager.lcdFontProperty.addListener((obs, oldVal, newVal) -> loadCgRom(newVal));
        loadCgRom(ConfigManager.lcdFontProperty.get());
    }

    private final byte[] cgRam = new byte[64];
    private final char[] ddRam = new char[80];

    private int busyTimer;
    private int blinkTimer = 0;

    private boolean lastEnable;
    private int lastState;
    private boolean secondData;
    private int dataBuffer;
    private int readBuffer;

    private boolean displayOn;
    private boolean cursorOn;
    private boolean blinkOn;

    private boolean shift;
    private boolean incMode;
    private int scroll;

    private boolean fourBit;
    private LcdMode mode;

    private boolean ddRamAccess;
    private int address;

    public LCD() {
        powerCycle();
    }
    public void powerCycle() {
        for (int i = 0; i < cgRam.length; i++) {
            cgRam[i] = (byte) (((i % 2) == 0) ? 0xff : 0x00);
        }
        reset();
        secondData = false;
    }
    private void reset() {
        clear();
        function(0b1_0000);  // 8-bit, 1 line, small font
        displayCtrl(0b000);  // display off, cursor off, blinking off
        entryMode(0b10);     // increment, no shift
    }

    public boolean isDisplayOn() {
        return displayOn;
    }
    public boolean getBlinkState() {
        return blinkOn && (blinkTimer >= BLINK_INTERVAL);
    }
    public boolean isCursorOn() {
        return isDisplayOn() & cursorOn;
    }
    public int getShiftOffset() {
        return scroll;
    }
    public LcdMode getMode() {
        return mode;
    }
    public int getCursorAddress() {
        return address;
    }

    public void update() {
        if (busyTimer > 0) busyTimer--;

        if (blinkTimer > 0) blinkTimer--;
        else blinkTimer = 2 * BLINK_INTERVAL;
    }

    /**
     * bits 0-3: Data
    **/
    public int get(int pinState) {
        if ((pinState & 0b100_0000) == 0) return 0x00;  // not enabled
        if ((pinState & 0b010_0000) == 0) return 0x00;  // not reading
        return (readBuffer & 0xf0) >> 4;
    }
    /**
     * bits 0-3: Data<br>
     * bit   4:  RS<br>
     * bit   5:  R/W<br>
     * bit   6:  E
    **/
    public void set(int pinState) {
        boolean enable = (pinState & 0b100_0000) != 0;
        if (enable) { // E is high
            lastState = pinState;
            if ((pinState & 0b010_0000) == 0) { // writing?
                readBuffer = 0x00;
            } else {
                if (fourBit) readBuffer = getReadValue(pinState) << (secondData ? 4 : 0);
                else readBuffer = getReadValue(pinState);
            }
        } else if (lastEnable) { // falling edge on E
            if (busyTimer <= 0) { // if not busy
                boolean write = ((lastState & 0b010_0000) == 0);
                boolean rs = ((lastState & 0b001_0000) != 0);
                if (fourBit) {
                    boolean second = secondData;
                    secondData = !secondData;
                    if (write) {
                        if (second) {
                            int data = dataBuffer | (lastState & 0x0f);
                            if (rs) executeWrite(data);
                            else executeInstruction(data);
                            dataBuffer = 0x00;
                        } else {
                            dataBuffer = (lastState & 0x0f) << 4;
                        }
                    } else {
                        if (rs && second) executeRead();
                    }
                } else {
                    if (write) {
                        int data = (lastState & 0x0f) << 4;
                        if (rs) executeWrite(data);
                        else executeInstruction(data);
                    } else {
                        if (rs) executeRead();
                    }
                }
            }
        }
        if (!enable) {
            readBuffer = 0x00;
        }
        lastEnable = enable;
    }

    private int getReadValue(int pinState) {
        boolean rs = (pinState & 0b001_0000) != 0;
        if (rs) {
            if (busyTimer > 0) return 0x00;  // read 0x00 when busy
            if (ddRamAccess) {
                int a = convertDisplayAddress();
                return (a >= 0) ? ddRam[a] : 0x00;
            } else {
                return cgRam[address & 0x3f];
            }
        } else {
            return (address & 0x7f) | ((busyTimer > 0) ? 0x80 : 0x00);
        }
    }
    private void executeRead() {
        if (busyTimer <= 0) advanceAddress();
    }
    private void executeWrite(int data) {
        data &= 0xff;
        if (ddRamAccess) {
            int a = convertDisplayAddress();
            if (a >= 0) {
                ddRam[a] = (char) data;
            }
            if (shift) scrollDisplay(incMode ? 1 : -1);
        } else {
            cgRam[address & 0x3f] = (byte) data;
        }
        busyTimer = BUSY_37uS;
        advanceAddress();
    }
    private int convertDisplayAddress() {
        if (mode == LcdMode.TwoLines) {
            int a = address;
            boolean lineTwo = false;
            if (address >= 0x40) {
                a = address - 0x40;
                lineTwo = true;
            }
            return (a < CHARS_PER_LINE) ? (a + (lineTwo ? CHARS_PER_LINE : 0)) : -1;
        } else {
            return (address < TOTAL_CHAR_COUNT) ? address : -1;
        }
    }

    private void advanceAddress() {
        address += incMode ? 1 : -1;
        fixAddress();
    }
    private void fixAddress() {
        if (ddRamAccess) {
            if (mode == LcdMode.TwoLines) {
                if (address < 0x00) address = 0x3f + CHARS_PER_LINE;
                else if (address == 0x3f) address = CHARS_PER_LINE - 1;
                else if (address == CHARS_PER_LINE) address = 0x40;
                else if (address >= 0x40 + CHARS_PER_LINE) address = 0;
            } else {
                int wrap = TOTAL_CHAR_COUNT;
                address = (address + wrap) % wrap;
            }
        } else {
            address &= 0x3f;
        }
    }

    private void executeInstruction(int value) {
        if (value == 0x00) return;

        int i = 0;
        for (int s = 0; s < 8; s++) {
            if (((value << s) & 0b1000_0000) != 0) {
                i = s;
                break;
            }
        }
        busyTimer = switch (i) {
            case 7 -> clear();
            case 6 -> home();
            case 5 -> entryMode(value);
            case 4 -> displayCtrl(value);
            case 3 -> cursorShift(value);
            case 2 -> function(value);
            case 1 -> cgRamAddress(value);
            case 0 -> ddRamAddress(value);
            default -> throw new InvalidParameterException("[!] Invalid LCD instruction!");
        };
    }
    private int clear() {
        Arrays.fill(ddRam, ' ');
        home();
        incMode = true;
        return BUSY_1520uS;
    }
    private int home() {
        ddRamAddress(0);
        scroll = 0;
        return BUSY_1520uS;
    }
    private int entryMode(int value) {
        shift   = (value & 0b01) != 0;
        incMode = (value & 0b10) != 0;
        return BUSY_37uS;
    }
    private int displayCtrl(int value) {
        displayOn = (value & 0b100) != 0;
        cursorOn  = (value & 0b010) != 0;
        blinkOn   = (value & 0b001) != 0;
        return BUSY_37uS;
    }
    private int cursorShift(int value) {
        int offset = ((value & 0b0100) != 0) ? 1 : -1;
        if ((value & 0b1000) != 0) {
            // display shift
            scrollDisplay(offset);
        } else {
            // cursor move
            if (ddRamAccess) {
                address += offset;
                fixAddress();
            } else {
                address = (address + offset) & 0x3f;
            }
        }
        return BUSY_37uS;
    }
    private int function(int value) {
        fourBit = (value & 0b1_0000) == 0;
        if (fourBit) secondData = false;

        int modeBits = (value & 0b0_1100) >> 2;
        mode = switch (modeBits) {
            case 0b00 -> LcdMode.OneLine;
            case 0b01 -> LcdMode.BigFont;
            default   -> LcdMode.TwoLines;
        };
        scroll %= (mode == LcdMode.TwoLines) ? CHARS_PER_LINE : TOTAL_CHAR_COUNT;
        return BUSY_37uS;
    }
    private int cgRamAddress(int value) {
        address = value & 0x3f;
        ddRamAccess = false;
        return BUSY_37uS;
    }
    private int ddRamAddress(int value) {
        address = value & 0x7f;
        ddRamAccess = true;
        return BUSY_37uS;
    }

    private void scrollDisplay(int offset) {
        int wrap = (mode == LcdMode.TwoLines) ? CHARS_PER_LINE : TOTAL_CHAR_COUNT;
        scroll = (scroll + offset + wrap) % wrap;
    }

    public char getDisplayChar(int line, int i) {
        int wrap = (mode == LcdMode.TwoLines) ? CHARS_PER_LINE : TOTAL_CHAR_COUNT;
        return ddRam[(40 * line) + ((i + scroll) % wrap)];
    }

    public byte readCgRam(int address) {
        address &= 0x3f;
        return cgRam[address];
    }
    public byte readCgRom(int address) {
        address &= 0xfff;
        return cgRom[address];
    }

    @SuppressWarnings("CallToPrintStackTrace")
    private static void loadCgRom(LcdFont font) {
        String file = font.name().toLowerCase();
        try {
            byte[] data = EmuHelper.readResourceFile("lcd/fonts/%s.rom".formatted(file));
            System.arraycopy(data, 0, cgRom, 0, Math.min(data.length, cgRom.length));
        } catch (Exception e) {
            System.err.printf("[!] Could not load CG-ROM %s!\n", file);
            e.printStackTrace();
        }
    }
}
