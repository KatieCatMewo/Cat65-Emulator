package org.kittykat.cat65.core;

import javafx.beans.property.*;
import org.kittykat.cat65.settings.*;
import org.kittykat.cat65.window.SerialTerminalController;

public abstract class ConfigManager {
    public static final double MIN_UPDATE_SPEED = 0.001d;
    public static final double MAX_UPDATE_SPEED = 10d;
    public static final double DEFAULT_UPDATE_SPEED = 1d;
    public static final DoubleProperty updateSpeedProperty = new SimpleDoubleProperty(DEFAULT_UPDATE_SPEED);
    public static final int DEFAULT_UPDATE_PERIOD = 100; // 10 MHz
    public static final double DEFAULT_UPDATE_MHZ = 1_000d / DEFAULT_UPDATE_PERIOD;
    public static volatile int updatePeriod = (int) (DEFAULT_UPDATE_PERIOD / updateSpeedProperty.get());

    public static final int MIN_CLOCK_PERIOD = 100;          // 10 MHz
    public static final int MAX_CLOCK_PERIOD = 100_000_000;  // 10 Hz
    public static final int DEFAULT_CLOCK_PERIOD = 1_000;    //  1 MHz
    public static final IntegerProperty clockPeriodProperty = new SimpleIntegerProperty(DEFAULT_CLOCK_PERIOD);
    public static volatile int clockPeriod = clockPeriodProperty.get();

    public static final ObjectProperty<LcdType> lcdTypeProperty = new SimpleObjectProperty<>(LcdType.Blue_LCD);
    public static final ObjectProperty<LcdFont> lcdFontProperty = new SimpleObjectProperty<>(LcdFont.HD44780_A00);

    public static final ObjectProperty<NewLineVariant> terminalNewLineVariant = new SimpleObjectProperty<>(NewLineVariant.CR);

    public static final BooleanProperty vsyncProperty = new SimpleBooleanProperty(true);
    public static volatile boolean vsync = vsyncProperty.get();

    public static final int MIN_MASTER_VOL     = 0;
    public static final int MAX_MASTER_VOL     = 100;
    public static final int DEFAULT_MASTER_VOL = MAX_MASTER_VOL;
    public static final IntegerProperty masterVolumeProperty = new SimpleIntegerProperty(DEFAULT_MASTER_VOL);
    public static volatile float masterVolume = masterVolumeProperty.get() / 100f;

    static {
        updateSpeedProperty.addListener(
                (obs, oldVal, newVal) -> updatePeriod = (int) (DEFAULT_UPDATE_PERIOD / newVal.doubleValue())
        );
        clockPeriodProperty.addListener((obs, oldVal, newVal) -> clockPeriod = newVal.intValue());
        vsyncProperty.addListener((obs, oldVal, newVal) -> vsync = newVal);
        masterVolumeProperty.addListener((obs, oldVal, newVal) -> masterVolume = newVal.intValue() / 100f);
    }

    public static double getTargetUpdateSpeed() {
        return (1_000_000_000d / DEFAULT_UPDATE_PERIOD) * updateSpeedProperty.get();
    }
    public static double getTargetClockSpeed() {
        return (1_000_000_000d / clockPeriod);
    }

    public static void outputSerial(char c) {
        SerialTerminalController terminal = MainManager.mainWindowController.terminal;
        if (terminal != null) terminal.print(c);
    }
    public static boolean isSerialBufferEmpty() {
        SerialTerminalController terminal = MainManager.mainWindowController.terminal;
        if (terminal != null) {
            return terminal.isBufferEmpty();
        }
        return true;
    }
    public static char pollSerial() {
        char c = '\0';
        SerialTerminalController terminal = MainManager.mainWindowController.terminal;
        if (terminal != null) {
            c = terminal.pollChar();
        }
        return c;
    }
}
