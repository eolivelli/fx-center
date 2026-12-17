package dev.olivelli.fxcenter.desktop;

import dev.olivelli.fxcenter.core.ShowController;
import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Paths;
import javax.imageio.ImageIO;
import javax.swing.JCheckBox;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;

/**
 * Manual check, not a test: the seek slider against a real show folder, at
 * volume zero. Plays the selected cue, clicks the middle of the slider, then
 * pauses and clicks at three quarters, then checks that repeat restarts the
 * cue at its end; prints where the cue is each time.
 *
 * <pre>java -cp desktop/target/test-classes:desktop/target/fx-center-*.jar \
 *     dev.olivelli.fxcenter.desktop.SeekCheck HOME_DIR out.png</pre>
 */
public final class SeekCheck {

    private SeekCheck() {
    }

    public static void main(String[] args) throws Exception {
        Theme.install();
        MainWindow[] w = new MainWindow[1];
        SwingUtilities.invokeAndWait(() -> {
            w[0] = new MainWindow(Paths.get(args[0]));
            w[0].setVisible(true);
        });
        Thread.sleep(4000);
        ShowController c = w[0].controllerForTests();
        c.setVolume(0);
        JSlider slider = field(w[0], "seekBar");
        System.out.println("idle: slider enabled=" + slider.isEnabled());
        c.go();
        Thread.sleep(1500);
        System.out.println("playing " + c.playingCue().title() + ": " + c.positionMillis() + " / " + c.durationMillis()
                + " ms, slider enabled=" + slider.isEnabled());

        click(slider, 0.5);
        Thread.sleep(1000);
        System.out.println("after click at 1/2: " + c.positionMillis() + " ms, state " + c.state());
        SwingUtilities.invokeAndWait(() -> paint(w[0], args[1]));

        c.pauseOrResume();
        click(slider, 0.75);
        Thread.sleep(1000);
        long a = c.positionMillis();
        Thread.sleep(500);
        System.out.println("paused, click at 3/4: " + a + " ms, half a second later " + c.positionMillis()
                + " ms, state " + c.state());
        c.pauseOrResume();
        Thread.sleep(1000);
        System.out.println("resumed: " + c.positionMillis() + " ms, state " + c.state());
        JCheckBox repeat = checkbox(w[0]);
        SwingUtilities.invokeAndWait(repeat::doClick);
        click(slider, 0.95);
        Thread.sleep(1500);
        System.out.println("repeat on, jumped near the end: " + c.positionMillis() + " ms, state " + c.state()
                + ", playing " + c.playingIndex() + ", selected " + c.selectedIndex());
        SwingUtilities.invokeAndWait(() -> paint(w[0], args[1].replace(".png", "-repeat.png")));
        SwingUtilities.invokeAndWait(repeat::doClick);
        click(slider, 0.95);
        Thread.sleep(1500);
        System.out.println("repeat off, jumped near the end: state " + c.state() + ", selected " + c.selectedIndex());
        c.setFadeMillis(0);
        c.stop();
        Thread.sleep(300);
        System.exit(0);
    }

    /** Press and release on the track at a fraction of its width, as a mouse would. */
    private static void click(JSlider s, double fraction) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            javax.swing.plaf.basic.BasicSliderUI ui = (javax.swing.plaf.basic.BasicSliderUI) s.getUI();
            int target = (int) Math.round(s.getMinimum() + fraction * (s.getMaximum() - s.getMinimum()));
            int x = 0;
            while (x < s.getWidth() && ui.valueForXPosition(x) < target) {
                x++;
            }
            int y = s.getHeight() / 2;
            long t = System.currentTimeMillis();
            s.dispatchEvent(new MouseEvent(s, MouseEvent.MOUSE_PRESSED, t, InputEvent.BUTTON1_DOWN_MASK, x, y, 1,
                    false, MouseEvent.BUTTON1));
            s.dispatchEvent(new MouseEvent(s, MouseEvent.MOUSE_RELEASED, t + 50, 0, x, y, 1, false,
                    MouseEvent.BUTTON1));
        });
    }

    private static JCheckBox checkbox(Component c) {
        if (c instanceof JCheckBox) {
            return (JCheckBox) c;
        }
        if (c instanceof java.awt.Container) {
            for (Component k : ((java.awt.Container) c).getComponents()) {
                JCheckBox b = checkbox(k);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    private static <T> T field(Object o, String name) throws ReflectiveOperationException {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        T t = (T) f.get(o);
        return t;
    }

    private static void paint(Component c, String out) {
        BufferedImage img = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
        c.paint(img.getGraphics());
        try {
            ImageIO.write(img, "png", new File(out));
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }
}
