package searchdb;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;
import searchdb.db.DbConfig;
import searchdb.search.SearchException;
import searchdb.tokenize.QueryParser;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.text.ParseException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

final class SearchWindow {
    private static final Color BACKGROUND = new Color(0xF5F7FB);
    private static final Color INK = new Color(0x17243A);
    private static final Color MUTED = new Color(0x52647D);
    private static final Color ERROR = new Color(0xA22231);

    private final JFrame frame = new JFrame("SearchDB");
    private final JTextField query = new JTextField("database index", 22);
    private final ButtonGroup modes = new ButtonGroup();
    private final JSpinner limit = new JSpinner(new SpinnerNumberModel(10, 1, 100, 1));
    private final JButton search = new JButton("Search");
    private final JLabel status = new JLabel("Enter a query to find matching documents.");
    private final DefaultTableModel results = new DefaultTableModel(
            new String[]{"ID", "Document title", "BM25 score"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    static void open() {
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalArgumentException("The desktop interface requires a graphical session.");
        }
        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            UIManager.put("Component.arc", 10);
            UIManager.put("Button.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("Table.alternateRowColor", new Color(0xF6F8FC));
            new SearchWindow().show();
        });
    }

    private void show() {
        JPanel page = new JPanel(new BorderLayout(0, 16));
        page.setBackground(BACKGROUND);
        page.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));
        page.add(controls(), BorderLayout.NORTH);
        page.add(resultTable(), BorderLayout.CENTER);
        status.setForeground(MUTED);
        page.add(status, BorderLayout.SOUTH);

        frame.setContentPane(page);
        frame.getRootPane().putClientProperty(FlatClientProperties.USE_WINDOW_DECORATIONS, false);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(650, 380));
        frame.setSize(850, 520);
        frame.setLocationRelativeTo(null);
        frame.getRootPane().setDefaultButton(search);
        frame.setVisible(true);
        query.requestFocusInWindow();
        query.selectAll();
    }

    private JPanel controls() {
        JPanel header = new JPanel(new BorderLayout(0, 16));
        header.setOpaque(false);
        JLabel title = new JLabel("SearchDB");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 30f));
        title.setForeground(INK);
        header.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        limit.setPreferredSize(new Dimension(64, limit.getPreferredSize().height));
        search.setPreferredSize(new Dimension(94, 36));
        search.addActionListener(event -> runSearch());
        var cell = new GridBagConstraints();
        cell.anchor = GridBagConstraints.SOUTH;
        cell.fill = GridBagConstraints.HORIZONTAL;
        cell.insets = new Insets(0, 0, 0, 12);
        cell.gridy = 0;
        cell.weightx = 1;
        form.add(field("Search terms", query), cell);
        cell.weightx = 0;
        form.add(field("Top K", limit), cell);
        cell.insets.right = 0;
        form.add(search, cell);
        header.add(form, BorderLayout.CENTER);
        header.add(modeChoices(), BorderLayout.SOUTH);
        return header;
    }

    private JPanel modeChoices() {
        JPanel row = new JPanel(new BorderLayout(14, 0));
        row.setOpaque(false);
        JLabel label = new JLabel("Mode");
        label.setForeground(MUTED);
        row.add(label, BorderLayout.WEST);

        JPanel choices = new JPanel(new FlowLayout(FlowLayout.LEADING, 14, 0));
        choices.setOpaque(false);
        choices.getAccessibleContext().setAccessibleName("Search mode");
        for (var mode : SearchRunner.Mode.values()) {
            var button = new JRadioButton(mode.toString(), mode == SearchRunner.Mode.BM25);
            button.setActionCommand(mode.name());
            modes.add(button);
            choices.add(button);
        }
        row.add(choices, BorderLayout.CENTER);
        return row;
    }

    private static JPanel field(String label, JComponent input) {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setOpaque(false);
        JLabel caption = new JLabel(label);
        caption.setForeground(MUTED);
        caption.setLabelFor(input);
        panel.add(caption, BorderLayout.NORTH);
        Dimension preferred = input.getPreferredSize();
        input.setPreferredSize(new Dimension(preferred.width, 36));
        panel.add(input, BorderLayout.CENTER);
        return panel;
    }

    private JScrollPane resultTable() {
        JTable table = new JTable(results);
        table.setFillsViewportHeight(true);
        table.setRowHeight(34);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(74);
        table.getColumnModel().getColumn(0).setMaxWidth(110);
        table.getColumnModel().getColumn(1).setPreferredWidth(530);
        table.getColumnModel().getColumn(2).setPreferredWidth(118);
        table.getColumnModel().getColumn(2).setMaxWidth(160);
        var titleRenderer = new DefaultTableCellRenderer();
        titleRenderer.putClientProperty("html.disable", true);
        table.getColumnModel().getColumn(1).setCellRenderer(titleRenderer);
        var numberRenderer = new DefaultTableCellRenderer();
        numberRenderer.setHorizontalAlignment(JLabel.RIGHT);
        table.getColumnModel().getColumn(0).setCellRenderer(numberRenderer);
        table.getColumnModel().getColumn(2).setCellRenderer(numberRenderer);
        return new JScrollPane(table);
    }

    private void runSearch() {
        results.setRowCount(0);
        String input = query.getText();
        var selected = SearchRunner.Mode.valueOf(modes.getSelection().getActionCommand());
        final int topK;
        try {
            limit.commitEdit();
            topK = (Integer) limit.getValue();
            QueryParser.validateTopK(topK);
        } catch (ParseException | IllegalArgumentException failure) {
            showStatus("Top K must be an integer from 1 to 100.", true);
            return;
        }

        final List<String> terms;
        try {
            terms = QueryParser.parseAnd(input);
        } catch (IllegalArgumentException failure) {
            showStatus(failure.getMessage(), true);
            return;
        }

        setSearching(true);
        showStatus("Searching…", false);
        new SwingWorker<SearchRunner.Result, Void>() {
            @Override
            protected SearchRunner.Result doInBackground() throws SQLException {
                try (var connection = DbConfig.fromEnvironment().connect()) {
                    return SearchRunner.run(connection, selected, terms, topK, true, false);
                }
            }

            @Override
            protected void done() {
                try {
                    display(get(), selected);
                } catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                    showStatus("Search interrupted.", true);
                } catch (ExecutionException failure) {
                    showStatus(errorMessage(failure.getCause()), true);
                } finally {
                    setSearching(false);
                }
            }
        }.execute();
    }

    private void display(SearchRunner.Result result, SearchRunner.Mode selected) {
        for (var hit : result.hits()) {
            String score = selected == SearchRunner.Mode.BM25
                    ? String.format(Locale.ROOT, "%.6f", hit.score()) : "—";
            results.addRow(new Object[]{hit.docId(), result.titles().getOrDefault(hit.docId(), ""), score});
        }
        int count = result.hits().size();
        showStatus(count == 0 ? "No matches." : count + (count == 1 ? " result" : " results"), false);
    }

    private void setSearching(boolean searching) {
        search.setEnabled(!searching);
        query.setEnabled(!searching);
        modes.getElements().asIterator().forEachRemaining(button -> button.setEnabled(!searching));
        limit.setEnabled(!searching);
    }

    private void showStatus(String text, boolean error) {
        status.setForeground(error ? ERROR : MUTED);
        status.setText(text);
    }

    private static String errorMessage(Throwable failure) {
        return switch (failure) {
            case SQLException sql -> Main.databaseErrorMessage(sql.getSQLState());
            case SearchException search -> Main.databaseErrorMessage(search.sqlState());
            case IllegalArgumentException input -> input.getMessage();
            default -> "Search failed.";
        };
    }
}
