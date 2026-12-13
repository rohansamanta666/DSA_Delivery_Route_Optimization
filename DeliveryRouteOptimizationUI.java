import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Swing viva demo UI for Case Study No. 75 - Delivery Route Optimization.
 *
 * Lets a viewer edit the depot/delivery-point distance matrix, run the
 * actual Bitmask DP solver on it, and see the resulting tour as both a
 * drawn route diagram and a step-by-step DP walkthrough. Reuses
 * {@link RouteSolver}, the same solver class used by the console program
 * ({@link DeliveryRouteOptimization}), so both interfaces always agree.
 *
 * Compile: javac RouteSolver.java DeliveryRouteOptimizationUI.java
 * Run:     java DeliveryRouteOptimizationUI
 */
public class DeliveryRouteOptimizationUI extends JFrame {

    /** Asymmetric example matrix from the case study report (n = 2). */
    private static final String[][] DEMO_ASYMMETRIC = {
            {"0", "5", "9"},
            {"8", "0", "2"},
            {"4", "7", "0"},
    };

    /** Larger symmetric example matrix from the case study report (n = 3). */
    private static final String[][] DEMO_SYMMETRIC = {
            {"0",  "10", "15", "20"},
            {"10", "0",  "35", "25"},
            {"15", "35", "0",  "30"},
            {"20", "25", "30", "0"},
    };

    // Palette, kept muted and high-contrast so the window reads well when projected.
    private static final Color BG          = new Color(0xF2, 0xF4, 0xF8);
    private static final Color CARD_BG     = Color.WHITE;
    private static final Color BORDER      = new Color(0xD8, 0xDE, 0xE8);
    private static final Color ACCENT      = new Color(0x2D, 0x5B, 0xE3);
    private static final Color ACCENT_DARK = new Color(0x1B, 0x36, 0x8F);
    private static final Color ACCENT_SOFT = new Color(0xEC, 0xF0, 0xFC);
    private static final Color TEXT        = new Color(0x1B, 0x20, 0x2B);
    private static final Color MUTED       = new Color(0x6B, 0x74, 0x86);
    private static final Color SUCCESS     = new Color(0x0F, 0x7A, 0x4A);
    private static final Color DANGER      = new Color(0xB3, 0x26, 0x26);
    private static final Color DANGER_SOFT = new Color(0xFD, 0xEC, 0xEC);
    private static final Color ROW_ALT     = new Color(0xF7, 0xF9, 0xFC);

    // Widgets kept as fields because solving, clearing and resizing have to
    // update them long after the layout has been built.
    private final JSpinner sizeSpinner = new JSpinner(new SpinnerNumberModel(2, 0, RouteSolver.MAX_N, 1));
    private final JLabel errorLabel = new JLabel();
    private final JPanel errorBanner = new JPanel(new BorderLayout());
    private final JLabel costValueLabel = new JLabel("—");
    private final JLabel routeValueLabel = new JLabel("—");
    private final JLabel legCostsLabel = new JLabel("Run the solver to see each leg's cost.");
    private final JLabel returnCostLabel = new JLabel("Return to depot (last leg): —");
    private final RouteDiagramPanel diagramPanel = new RouteDiagramPanel();

    // The matrix widgets are thrown away and rebuilt every time n changes,
    // so unlike the fields above they cannot be final.
    private JTable matrixTable;
    private JList<String> rowHeaderList;
    private DefaultTableModel matrixModel;
    private int currentN = 2;

    private final DefaultTableModel walkthroughModel =
            new DefaultTableModel(new Object[] {"Step", "Visited Set (mask)", "Last Stop", "Accumulated Cost"}, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    /**
     * Assembles the whole window: the dark title strip on top, the input column
     * (n spinner, buttons, distance matrix) on the left and the output column
     * (result, diagram, DP walkthrough) on the right. It then primes an empty
     * n = 2 matrix, blanks the result fields, and sizes the window to the
     * usable screen so it still fits a small projector.
     */
    public DeliveryRouteOptimizationUI() {
        super("Delivery Route Optimization");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(BG);

        add(buildHeader(), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(16, 0));
        content.setBackground(BG);
        content.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        content.add(buildLeftColumn(), BorderLayout.WEST);
        content.add(buildRightColumn(), BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);

        rebuildMatrix(currentN, null);
        clearResults();

        // Clamp to the usable screen so the window still fits a small projector.
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(960, 620));
        setPreferredSize(new Dimension(Math.min(1260, screen.width - 40), Math.min(900, screen.height - 40)));
        pack();
        setLocationRelativeTo(null);
    }

    // ---------------------------------------------------------------- layout

    /** The dark blue title strip: the case study name over a one-line summary of the method. */
    private JPanel buildHeader() {
        JLabel title = new JLabel("Delivery Route Optimization");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
        title.setForeground(Color.WHITE);

        JLabel subtitle = new JLabel(
                "Case Study No. 75   ·   Bitmask DP (Held–Karp)   ·   depot = 0, delivery points = 1…n");
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 13f));
        subtitle.setForeground(new Color(0xC3, 0xD0, 0xF7));

        JPanel text = new JPanel();
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.setOpaque(false);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(title);
        text.add(Box.createVerticalStrut(4));
        text.add(subtitle);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ACCENT_DARK);
        header.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));
        header.add(text, BorderLayout.WEST);
        return header;
    }

    /** Fixed-width input column: the "Setup" controls above the editable distance matrix. */
    private JPanel buildLeftColumn() {
        JPanel column = new JPanel(new BorderLayout(0, 16));
        column.setOpaque(false);
        column.setPreferredSize(new Dimension(440, 10));
        column.add(card("Setup", buildControlsContent()), BorderLayout.NORTH);
        column.add(card("Distance matrix  (cost from row → column)", buildMatrixContent()), BorderLayout.CENTER);
        return column;
    }

    /**
     * Output column: the (initially hidden) error banner and result card at the top,
     * the route diagram taking the flexible middle, and the DP walkthrough beneath.
     */
    private JPanel buildRightColumn() {
        JPanel topStack = new JPanel();
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));
        topStack.setOpaque(false);

        buildErrorBanner();
        errorBanner.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(errorBanner);

        JPanel resultCard = card("Result", buildResultContent());
        resultCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(resultCard);

        JPanel column = new JPanel(new BorderLayout(0, 16));
        column.setOpaque(false);
        column.add(topStack, BorderLayout.NORTH);
        column.add(card("Route diagram", diagramPanel), BorderLayout.CENTER);
        column.add(card("DP walkthrough  (selected route)", buildWalkthroughContent()), BorderLayout.SOUTH);
        return column;
    }

    /** Styles the red banner shown above the result card when the matrix cannot be parsed or solved. */
    private void buildErrorBanner() {
        errorLabel.setFont(errorLabel.getFont().deriveFont(Font.BOLD, 14f));
        errorLabel.setForeground(DANGER);
        errorBanner.setBackground(DANGER_SOFT);
        errorBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, DANGER),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        errorBanner.add(errorLabel, BorderLayout.CENTER);
        errorBanner.setVisible(false);
        errorBanner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
    }

    /**
     * The "Setup" card: the n spinner with its range hint and a Resize button,
     * two buttons that load the canned demo matrices, and the primary
     * "Optimize Route" button that runs the solver. Resizing and loading the
     * demo both clear the previous answer, since it no longer describes the input.
     */
    private JComponent buildControlsContent() {
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(CARD_BG);

        JLabel sizeLabel = new JLabel("Delivery points (n):");
        sizeLabel.setFont(sizeLabel.getFont().deriveFont(Font.PLAIN, 15f));
        sizeLabel.setForeground(TEXT);
        sizeSpinner.setFont(sizeSpinner.getFont().deriveFont(15f));
        ((JSpinner.DefaultEditor) sizeSpinner.getEditor()).getTextField().setColumns(3);

        JLabel rangeHint = new JLabel("0–" + RouteSolver.MAX_N);
        rangeHint.setFont(rangeHint.getFont().deriveFont(Font.PLAIN, 13f));
        rangeHint.setForeground(MUTED);

        FlatButton resizeButton = new FlatButton("Resize Matrix", CARD_BG, ACCENT, true);
        resizeButton.addActionListener(e -> {
            rebuildMatrix((Integer) sizeSpinner.getValue(), snapshotCurrentValues());
            clearResults();
        });

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setBackground(CARD_BG);
        row.add(sizeLabel);
        row.add(sizeSpinner);
        row.add(rangeHint);
        row.add(Box.createHorizontalStrut(4));
        row.add(resizeButton);
        capHeight(row);

        FlatButton asymmetricDemoButton = demoButton("Load Demo  (asymmetric, n = 2)", DEMO_ASYMMETRIC);
        FlatButton symmetricDemoButton = demoButton("Load Demo  (symmetric, n = 3)", DEMO_SYMMETRIC);

        FlatButton optimizeButton = new FlatButton("Optimize Route", ACCENT, Color.WHITE, false);
        optimizeButton.setFont(optimizeButton.getFont().deriveFont(Font.BOLD, 17f));
        optimizeButton.addActionListener(e -> optimizeRoute());
        optimizeButton.setFullWidth(48);
        capHeight(optimizeButton);

        content.add(row);
        content.add(Box.createVerticalStrut(10));
        content.add(asymmetricDemoButton);
        content.add(Box.createVerticalStrut(8));
        content.add(symmetricDemoButton);
        content.add(Box.createVerticalStrut(8));
        content.add(optimizeButton);
        return content;
    }

    /**
     * A full-width button that drops a canned matrix into the table, sets the n
     * spinner to match it, and clears the stale answer from the previous input.
     */
    private FlatButton demoButton(String label, String[][] matrix) {
        FlatButton button = new FlatButton(label, CARD_BG, ACCENT, true);
        button.addActionListener(e -> {
            sizeSpinner.setValue(matrix.length - 1);
            rebuildMatrix(matrix.length - 1, matrix);
            clearResults();
        });
        button.setFullWidth(42);
        capHeight(button);
        return button;
    }

    /**
     * The editable distance matrix: a JTable of travel costs with blue column
     * headers and a matching row-header strip, wrapped in a scroll pane so wide
     * matrices scroll instead of being squashed into the column width.
     */
    private JComponent buildMatrixContent() {
        matrixModel = new DefaultTableModel();
        matrixTable = new JTable(matrixModel);
        matrixTable.setFont(matrixTable.getFont().deriveFont(15f));
        matrixTable.setRowHeight(34);
        matrixTable.setGridColor(BORDER);
        matrixTable.setShowGrid(true);
        matrixTable.setIntercellSpacing(new Dimension(1, 1));
        matrixTable.setSelectionBackground(ACCENT_SOFT);
        matrixTable.setSelectionForeground(TEXT);
        matrixTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        matrixTable.setDefaultRenderer(Object.class, stripedRenderer());
        styleHeader(matrixTable);

        rowHeaderList = new JList<>();
        rowHeaderList.setFixedCellWidth(58);
        rowHeaderList.setFixedCellHeight(35);
        rowHeaderList.setCellRenderer(rowHeaderRenderer());

        JScrollPane scroll = new JScrollPane(matrixTable);
        scroll.setRowHeaderView(rowHeaderList);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        scroll.getViewport().setBackground(CARD_BG);

        JPanel corner = new JPanel();
        corner.setBackground(ACCENT);
        scroll.setCorner(JScrollPane.UPPER_LEFT_CORNER, corner);
        return scroll;
    }

    /** The "Result" card: the minimum cost as a large figure, the chosen route beside it, and the per-leg breakdown underneath. */
    private JComponent buildResultContent() {
        costValueLabel.setFont(costValueLabel.getFont().deriveFont(Font.BOLD, 46f));
        costValueLabel.setForeground(SUCCESS);
        routeValueLabel.setFont(routeValueLabel.getFont().deriveFont(Font.BOLD, 25f));
        routeValueLabel.setForeground(TEXT);
        legCostsLabel.setFont(legCostsLabel.getFont().deriveFont(Font.PLAIN, 14f));
        legCostsLabel.setForeground(MUTED);

        JPanel costBox = new JPanel();
        costBox.setLayout(new BoxLayout(costBox, BoxLayout.Y_AXIS));
        costBox.setBackground(CARD_BG);
        costBox.add(caption("MINIMUM TOUR COST"));
        costBox.add(costValueLabel);

        JPanel routeBox = new JPanel();
        routeBox.setLayout(new BoxLayout(routeBox, BoxLayout.Y_AXIS));
        routeBox.setBackground(CARD_BG);
        routeBox.add(caption("ROUTE"));
        routeBox.add(routeValueLabel);

        JPanel top = new JPanel(new BorderLayout(36, 0));
        top.setBackground(CARD_BG);
        top.add(costBox, BorderLayout.WEST);
        top.add(routeBox, BorderLayout.CENTER);

        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBackground(CARD_BG);
        content.add(top, BorderLayout.CENTER);
        content.add(legCostsLabel, BorderLayout.SOUTH);
        return content;
    }

    /** The "DP walkthrough" card: the read-only trace table, with the cost of the closing leg called out below it. */
    private JComponent buildWalkthroughContent() {
        JTable table = new JTable(walkthroughModel);
        table.setFont(table.getFont().deriveFont(14f));
        table.setRowHeight(28);
        table.setGridColor(BORDER);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(ACCENT_SOFT);
        table.setSelectionForeground(TEXT);
        table.setDefaultRenderer(Object.class, stripedRenderer());
        styleHeader(table);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(10, 170));
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        scroll.getViewport().setBackground(CARD_BG);

        returnCostLabel.setFont(returnCostLabel.getFont().deriveFont(Font.BOLD, 15f));
        returnCostLabel.setForeground(ACCENT_DARK);
        returnCostLabel.setBorder(BorderFactory.createEmptyBorder(10, 2, 0, 0));

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(CARD_BG);
        content.add(scroll, BorderLayout.CENTER);
        content.add(returnCostLabel, BorderLayout.SOUTH);
        return content;
    }

    // ---------------------------------------------------------------- small UI helpers

    /** Wraps content in a white card with a small muted title, the main building block of the layout. */
    private static JPanel card(String title, Component content) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(CARD_BG);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(12, 14, 14, 14)));
        panel.add(caption(title.toUpperCase()), BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    private static JLabel caption(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 12f));
        label.setForeground(MUTED);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    /** Stops a component in a vertical BoxLayout from stretching past its natural height. */
    private static void capHeight(JComponent component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
    }

    private static void styleHeader(JTable table) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
        renderer.setHorizontalAlignment(SwingConstants.CENTER);
        renderer.setBackground(ACCENT);
        renderer.setForeground(Color.WHITE);
        renderer.setOpaque(true);
        renderer.setFont(table.getFont().deriveFont(Font.BOLD, 14f));
        renderer.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
        table.getTableHeader().setDefaultRenderer(renderer);
        table.getTableHeader().setReorderingAllowed(false);
    }

    private static DefaultTableCellRenderer stripedRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? CARD_BG : ROW_ALT);
                    c.setForeground(TEXT);
                }
                return c;
            }
        };
    }

    private static ListCellRenderer<Object> rowHeaderRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                label.setHorizontalAlignment(SwingConstants.CENTER);
                label.setFont(label.getFont().deriveFont(Font.BOLD, 14f));
                label.setForeground(index == 0 ? ACCENT_DARK : TEXT);
                label.setBackground(ACCENT_SOFT);
                label.setOpaque(true);
                label.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 1, BORDER));
                return label;
            }
        };
    }

    /** Flat, rounded button that looks the same under every look and feel. */
    private static class FlatButton extends JButton {
        private final Color fill;
        private final Color hover;
        private final boolean outlined;

        FlatButton(String text, Color fill, Color foreground, boolean outlined) {
            super(text);
            this.fill = fill;
            this.outlined = outlined;
            this.hover = outlined ? ACCENT_SOFT : ACCENT_DARK;
            setForeground(foreground);
            setFont(getFont().deriveFont(Font.BOLD, 14f));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
            setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        }

        void setFullWidth(int height) {
            setPreferredSize(new Dimension(Integer.MAX_VALUE, height));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getModel().isRollover() ? hover : fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            if (outlined) {
                g2.setColor(BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ---------------------------------------------------------------- route diagram

    /** Draws the depot and delivery points on a circle, with arrows along the chosen tour. */
    private static class RouteDiagramPanel extends JPanel {
        private int nodeCount = 1;
        private int[] route;
        private long[] legCosts;

        RouteDiagramPanel() {
            setBackground(CARD_BG);
            setPreferredSize(new Dimension(10, 330));
        }

        /** Supplies a new tour to draw (or nulls to show only the nodes) and repaints. */
        void setData(int nodeCount, int[] route, long[] legCosts) {
            this.nodeCount = Math.max(1, nodeCount);
            this.route = route;
            this.legCosts = legCosts;
            repaint();
        }

        /** Radius of a node circle; shrinks once there are enough points to crowd each other. */
        private double nodeRadius(int index) {
            double base = nodeCount > 10 ? 18 : 22;
            return index == 0 ? base + 4 : base;
        }

        /**
         * Depot sits at the top, the delivery points spread evenly clockwise around it.
         * The layout is an ellipse rather than a circle so it fills a wide, short panel.
         */
        private Point2D[] nodePositions(int width, int height) {
            Point2D[] points = new Point2D[nodeCount];
            double cx = width / 2.0;
            double cy = height / 2.0;
            if (nodeCount == 1) {
                points[0] = new Point2D.Double(cx, cy);
                return points;
            }
            double rx = Math.max(70, width / 2.0 - 80);
            double ry = Math.max(60, height / 2.0 - 54);
            for (int i = 0; i < nodeCount; i++) {
                double angle = -Math.PI / 2 + 2 * Math.PI * i / nodeCount;
                points[i] = new Point2D.Double(cx + rx * Math.cos(angle), cy + ry * Math.sin(angle));
            }
            return points;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Edges are drawn before the nodes so the circles sit on top of the
            // arrowheads, then a legend line explains the solid/dashed distinction
            // (or prompts the viewer to run the solver when there is no tour yet).
            Point2D[] points = nodePositions(getWidth(), getHeight());

            if (route != null && route.length > 1) {
                for (int i = 0; i < route.length - 1; i++) {
                    boolean isReturn = i == route.length - 2;
                    long cost = legCosts != null && i < legCosts.length ? legCosts[i] : 0;
                    drawEdge(g2, points[route[i]], points[route[i + 1]],
                            nodeRadius(route[i]), nodeRadius(route[i + 1]), cost, isReturn);
                }
            }

            for (int i = 0; i < nodeCount; i++) {
                drawNode(g2, points[i], i);
            }

            if (route == null) {
                g2.setColor(MUTED);
                g2.setFont(getFont().deriveFont(Font.PLAIN, 14f));
                String hint = "Click “Optimize Route” to draw the cheapest tour.";
                g2.drawString(hint, 10, getHeight() - 12);
            } else {
                g2.setColor(MUTED);
                g2.setFont(getFont().deriveFont(Font.PLAIN, 12f));
                g2.drawString("Solid = delivery leg      Dashed = return to depot", 10, getHeight() - 12);
            }
            g2.dispose();
        }

        /** Draws one stop: a filled dark circle for the depot, an outlined one for a delivery point, with its index centred inside. */
        private void drawNode(Graphics2D g2, Point2D p, int index) {
            boolean depot = index == 0;
            double r = nodeRadius(index);
            Ellipse2D circle = new Ellipse2D.Double(p.getX() - r, p.getY() - r, r * 2, r * 2);

            g2.setColor(depot ? ACCENT_DARK : CARD_BG);
            g2.fill(circle);
            g2.setColor(depot ? ACCENT_DARK : ACCENT);
            g2.setStroke(new BasicStroke(2.4f));
            g2.draw(circle);

            String label = String.valueOf(index);
            g2.setFont(getFont().deriveFont(Font.BOLD, depot ? 18f : 16f));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(depot ? Color.WHITE : ACCENT);
            g2.drawString(label,
                    (float) (p.getX() - fm.stringWidth(label) / 2.0),
                    (float) (p.getY() + fm.getAscent() / 2.0 - 2));

            if (depot) {
                g2.setFont(getFont().deriveFont(Font.BOLD, 11f));
                FontMetrics cfm = g2.getFontMetrics();
                String caption = "DEPOT";
                g2.setColor(ACCENT_DARK);
                g2.drawString(caption, (float) (p.getX() - cfm.stringWidth(caption) / 2.0), (float) (p.getY() - r - 8));
            }
        }

        /**
         * Draws one leg as an arrow. Each edge is nudged sideways from the straight
         * line so that an asymmetric pair (i to j and j to i) never overlaps.
         */
        private void drawEdge(Graphics2D g2, Point2D from, Point2D to,
                              double fromRadius, double toRadius, long cost, boolean isReturn) {
            double dx = to.getX() - from.getX();
            double dy = to.getY() - from.getY();
            double len = Math.hypot(dx, dy);
            if (len < 1) return;

            double ux = dx / len;
            double uy = dy / len;
            double px = -uy; // unit perpendicular, left of travel direction
            double py = ux;
            double offset = 10;

            double x1 = from.getX() + ux * (fromRadius + 6) + px * offset;
            double y1 = from.getY() + uy * (fromRadius + 6) + py * offset;
            double x2 = to.getX() - ux * (toRadius + 12) + px * offset;
            double y2 = to.getY() - uy * (toRadius + 12) + py * offset;

            g2.setColor(isReturn ? MUTED : ACCENT);
            g2.setStroke(isReturn
                    ? new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, new float[] {8, 7}, 0)
                    : new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Line2D.Double(x1, y1, x2, y2));

            // Arrowhead at the far end, pointing along the direction of travel.
            double tipX = x2 + ux * 10;
            double tipY = y2 + uy * 10;
            Path2D head = new Path2D.Double();
            head.moveTo(tipX, tipY);
            head.lineTo(tipX - ux * 13 + px * 6.5, tipY - uy * 13 + py * 6.5);
            head.lineTo(tipX - ux * 13 - px * 6.5, tipY - uy * 13 - py * 6.5);
            head.closePath();
            g2.setStroke(new BasicStroke(1f));
            g2.fill(head);

            // Cost chip part-way along the leg, pushed further out so it clears the line and the nodes.
            String text = String.valueOf(cost);
            g2.setFont(getFont().deriveFont(Font.BOLD, 13f));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(text);
            int th = fm.getAscent();
            double mx = x1 + (x2 - x1) * 0.45 + px * 16;
            double my = y1 + (y2 - y1) * 0.45 + py * 16;

            g2.setColor(CARD_BG);
            g2.fillRoundRect((int) (mx - tw / 2.0 - 7), (int) (my - th / 2.0 - 5), tw + 14, th + 10, 9, 9);
            g2.setColor(isReturn ? MUTED : ACCENT);
            g2.drawRoundRect((int) (mx - tw / 2.0 - 7), (int) (my - th / 2.0 - 5), tw + 14, th + 10, 9, 9);
            g2.setColor(isReturn ? MUTED : ACCENT_DARK);
            g2.drawString(text, (float) (mx - tw / 2.0), (float) (my + th / 2.0 - 1));
        }
    }

    // ---------------------------------------------------------------- matrix handling

    /** Reads the matrix currently shown in the table, as a String grid, for preserving values on resize. */
    private String[][] snapshotCurrentValues() {
        int rows = matrixModel.getRowCount();
        int cols = matrixModel.getColumnCount();
        String[][] values = new String[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                Object v = matrixModel.getValueAt(i, j);
                values[i][j] = v == null ? "0" : v.toString();
            }
        }
        return values;
    }

    /**
     * Rebuilds the matrix table for n delivery points (size (n+1) x (n+1)).
     * Values from {@code oldValues} that fall within the new bounds are kept;
     * every other cell defaults to "0".
     */
    private void rebuildMatrix(int n, String[][] oldValues) {
        currentN = n;
        int size = n + 1;

        String[] columnNames = new String[size];
        String[] rowNames = new String[size];
        for (int i = 0; i < size; i++) {
            columnNames[i] = String.valueOf(i);
            rowNames[i] = String.valueOf(i);
        }

        Object[][] data = new Object[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                if (oldValues != null && i < oldValues.length && j < oldValues[i].length) {
                    data[i][j] = oldValues[i][j];
                } else {
                    data[i][j] = "0";
                }
            }
        }

        matrixModel.setDataVector(data, columnNames);
        rowHeaderList.setListData(rowNames);
        for (int c = 0; c < size; c++) {
            matrixTable.getColumnModel().getColumn(c).setPreferredWidth(56);
        }
    }

    // ---------------------------------------------------------------- solve + display

    /**
     * The "Optimize Route" action. Reads the table into a numeric matrix,
     * refusing anything that is not an integer, hands it to the shared solver,
     * and shows either the solver's complaint in the error banner or the full result.
     */
    private void optimizeRoute() {
        clearResults();

        // Pull every cell of the table out as a number; the first cell that is not
        // an integer stops the run and names its row and column.
        int size = currentN + 1;
        long[][] dist = new long[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                Object raw = matrixModel.getValueAt(i, j);
                String text = raw == null ? "" : raw.toString().trim();
                try {
                    dist[i][j] = Long.parseLong(text);
                } catch (NumberFormatException e) {
                    showError("Invalid value at row " + i + ", column " + j + ": \"" + text
                            + "\" is not an integer.");
                    return;
                }
            }
        }

        RouteSolver.Result result;
        try {
            result = RouteSolver.solve(currentN, dist);
        } catch (RuntimeException e) {
            showError(e.getMessage());
            return;
        }

        showResult(result);
    }

    /** Reveals the error banner with the given message and re-lays out the column around it. */
    private void showError(String message) {
        errorLabel.setText(message);
        errorBanner.setVisible(true);
        errorBanner.getParent().revalidate();
        errorBanner.repaint();
    }

    /** Returns every output field to its placeholder state, so a stale answer is never shown beside new input. */
    private void clearResults() {
        errorBanner.setVisible(false);
        costValueLabel.setText("—");
        costValueLabel.setForeground(MUTED);
        routeValueLabel.setText("—");
        routeValueLabel.setForeground(MUTED);
        legCostsLabel.setText("Run the solver to see each leg's cost.");
        returnCostLabel.setText("Return to depot (last leg): —");
        walkthroughModel.setRowCount(0);
        diagramPanel.setData(currentN + 1, null, null);
    }

    /**
     * Publishes one solver result across the whole output column: the headline cost
     * and route, the per-leg breakdown (with the n = 0 case worded separately, since
     * the courier never leaves), the DP trace rows, and the route diagram.
     */
    private void showResult(RouteSolver.Result result) {
        // Format the tour as "0 → 1 → 2 → 0".
        StringBuilder route = new StringBuilder();
        for (int i = 0; i < result.route.length; i++) {
            if (i > 0) route.append(" → ");
            route.append(result.route[i]);
        }

        costValueLabel.setText(String.valueOf(result.minCost));
        costValueLabel.setForeground(SUCCESS);
        routeValueLabel.setText(route.toString());
        routeValueLabel.setForeground(TEXT);

        if (result.legCosts.length == 0) {
            legCostsLabel.setText("No delivery points — the courier stays at the depot.");
            returnCostLabel.setText("Return to depot (last leg): 0  (courier never leaves)");
        } else {
            StringBuilder legs = new StringBuilder("Leg costs:   ");
            for (int i = 0; i < result.legCosts.length; i++) {
                if (i > 0) legs.append("      ");
                legs.append(result.route[i]).append("→").append(result.route[i + 1])
                        .append(" = ").append(result.legCosts[i]);
                if (i == result.legCosts.length - 1) legs.append("  (return)");
            }
            legCostsLabel.setText(legs.toString());
            returnCostLabel.setText("Return to depot (last leg): " + result.returnCost());
        }

        // Refill the DP trace table from scratch, numbering the steps from 1.
        walkthroughModel.setRowCount(0);
        int step = 1;
        for (RouteSolver.Step s : result.walkthrough) {
            walkthroughModel.addRow(new Object[] {step++, s.maskBinary, s.lastStop, s.accumulatedCost});
        }

        diagramPanel.setData(currentN + 1, result.route, result.legCosts);
    }

    /**
     * Entry point. Adopts the platform look and feel where possible, then builds
     * and shows the window on the event dispatch thread, as Swing requires.
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fall back to the default look and feel; the custom styling carries the design.
        }
        SwingUtilities.invokeLater(() -> new DeliveryRouteOptimizationUI().setVisible(true));
    }
}
