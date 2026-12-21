import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/** Multi-select dialog for the FX Tester build: args = ext folder, selection file. Exit 1 = cancelled. */
public class FxSelect {
    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]); Path sel = Paths.get(a[1]);
        File[] fs = dir.listFiles((d, n) -> n.endsWith(".kt") && !n.equals("ExtRegistry.kt"));
        if (fs == null) fs = new File[0];
        Arrays.sort(fs);
        Set<String> prev = new HashSet<>();
        if (Files.exists(sel)) prev.addAll(Files.readAllLines(sel));
        boolean first = prev.isEmpty();
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        JDialog d = new JDialog((Frame) null, "FX Tester: effect files to include", true);
        JPanel list = new JPanel(); list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        List<JCheckBox> boxes = new ArrayList<>();
        for (File f : fs) { JCheckBox b = new JCheckBox(f.getName(), first || prev.contains(f.getName())); boxes.add(b); list.add(b); }
        if (fs.length == 0) list.add(new JLabel("  No files in anim/ext/ yet: the tester will start empty."));
        JButton all = new JButton("All"), none = new JButton("None"), ok = new JButton("Start"), cancel = new JButton("Cancel");
        all.addActionListener(e -> boxes.forEach(b -> b.setSelected(true)));
        none.addActionListener(e -> boxes.forEach(b -> b.setSelected(false)));
        final boolean[] go = {false};
        ok.addActionListener(e -> { go[0] = true; d.dispose(); });
        cancel.addActionListener(e -> d.dispose());
        JPanel bar = new JPanel(); bar.add(all); bar.add(none); bar.add(ok); bar.add(cancel);
        d.add(new JScrollPane(list), BorderLayout.CENTER); d.add(bar, BorderLayout.SOUTH);
        d.getRootPane().setDefaultButton(ok);
        d.setSize(380, 440); d.setLocationRelativeTo(null); d.setAlwaysOnTop(true); d.setVisible(true);
        if (!go[0]) System.exit(1);
        List<String> out = new ArrayList<>();
        for (JCheckBox b : boxes) if (b.isSelected()) out.add(b.getText());
        Files.write(sel, out);
        System.exit(0);
    }
}
