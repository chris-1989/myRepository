package com.dmadmin.ui;

import com.dmadmin.model.DbConnectionProfile;
import com.dmadmin.pool.ConnectionPoolManager;
import com.dmadmin.util.SqlScriptReader;
import com.dmadmin.util.SwingComponents;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL更新面板：录入SQL语句执行，结果显示表格或消息。
 */
public class SqlUpdatePanel extends JPanel {

    private final SessionState session;
    private final JTextField fieldHost = new JTextField(16);
    private final JTextField fieldUser = new JTextField(16);
    private final JTextArea sqlArea = new JTextArea(6, 60);
    private final JButton runBtn = new JButton("运行");
    private final JButton importRunBtn = new JButton("导入并运行SQL");
    private final JTable resultTable = new JTable();
    private final JTextArea msgArea = new JTextArea(8, 60);
    private final JProgressBar progress = new JProgressBar(0, 1);

    public SqlUpdatePanel(SessionState session) {
        this.session = session;

        fieldHost.setEditable(false);
        fieldHost.setBackground(Color.WHITE);
        fieldUser.setEditable(false);
        fieldUser.setBackground(Color.WHITE);

        sqlArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        sqlArea.setLineWrap(true);
        sqlArea.setWrapStyleWord(true);

        resultTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        msgArea.setEditable(false);
        msgArea.setFont(new Font("Monospaced", Font.PLAIN, 12));

        progress.setStringPainted(false);
        progress.setVisible(false);

        runBtn.addActionListener(e -> runSql());
        importRunBtn.addActionListener(e -> importAndRunSqlFile());

        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        add(buildTopPanel(), BorderLayout.NORTH);
        add(buildCenterPanel(), BorderLayout.CENTER);
        add(progress, BorderLayout.SOUTH);

        syncFromSession();
    }

    public void syncFromSession() {
        if (session == null) return;
        DbConnectionProfile profile = session.getConnectionProfile();
        if (profile == null) return;
        fieldHost.setText(profile.getHost() + ":" + profile.getPort());
        fieldUser.setText(profile.getUsername());
    }

    private JPanel buildTopPanel() {
        JPanel top = new JPanel(new BorderLayout(0, 8));

        JPanel connBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 2));
        connBar.setBorder(BorderFactory.createTitledBorder("当前连接"));
        connBar.add(new JLabel("主机:"));
        connBar.add(fieldHost);
        connBar.add(new JLabel("用户:"));
        connBar.add(fieldUser);
        top.add(connBar, BorderLayout.NORTH);

        JPanel sqlPanel = new JPanel(new BorderLayout(4, 4));
        sqlPanel.setBorder(BorderFactory.createTitledBorder("SQL更新语句"));
        JScrollPane sqlScroll = new JScrollPane(sqlArea);
        sqlScroll.setPreferredSize(new Dimension(0, 120));
        sqlPanel.add(sqlScroll, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        importRunBtn.setPreferredSize(new Dimension(150, 30));
        runBtn.setPreferredSize(new Dimension(80, 30));
        btnPanel.add(importRunBtn);
        btnPanel.add(runBtn);
        sqlPanel.add(btnPanel, BorderLayout.SOUTH);

        top.add(sqlPanel, BorderLayout.CENTER);
        return top;
    }

    private JPanel buildCenterPanel() {
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT);

        JPanel tablePanel = new JPanel(new BorderLayout());
        tablePanel.setBorder(BorderFactory.createTitledBorder("查询结果"));
        JScrollPane tableScroll = new JScrollPane(resultTable);
        tableScroll.setPreferredSize(new Dimension(0, 200));
        tablePanel.add(tableScroll, BorderLayout.CENTER);
        split.setTopComponent(tablePanel);

        JPanel msgPanel = new JPanel(new BorderLayout());
        msgPanel.setBorder(BorderFactory.createTitledBorder("执行消息"));
        JScrollPane msgScroll = new JScrollPane(msgArea);
        msgScroll.setPreferredSize(new Dimension(0, 120));
        msgPanel.add(msgScroll, BorderLayout.CENTER);
        split.setBottomComponent(msgPanel);

        split.setResizeWeight(0.55);
        JPanel center = new JPanel(new BorderLayout());
        center.add(split, BorderLayout.CENTER);
        return center;
    }

    private void importAndRunSqlFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择 SQL 文件");
        chooser.setFileFilter(new FileNameExtensionFilter("SQL 文件 (*.sql)", "sql"));
        chooser.setAcceptAllFileFilterUsed(true);
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        try {
            String sql = SqlScriptReader.readSqlFile(file.toPath());
            sqlArea.setText(sql);
            sqlArea.setCaretPosition(0);
            runSql();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "读取 SQL 文件失败：\n" + ex.getMessage(),
                    "SQL 文件导入", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void runSql() {
        String sql = sqlArea.getText().trim();
        if (sql.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入SQL语句", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        DbConnectionProfile profile = session.getConnectionProfile();
        if (profile == null) {
            JOptionPane.showMessageDialog(this, "未连接数据库", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        clearResultTable();
        msgArea.setText("");
        runBtn.setEnabled(false);
        importRunBtn.setEnabled(false);
        progress.setVisible(true);
        progress.setIndeterminate(true);

        new SwingWorker<Void, Void>() {
            private String sqlExecuted;
            private List<String> columnNames;
            private List<String[]> rows;
            private String message;

            @Override
            protected Void doInBackground() {
                sqlExecuted = sql;
                try {
                    Connection conn = ConnectionPoolManager.getInstance()
                            .getConnection(session.getConnectionId());
                    long start = System.currentTimeMillis();
                    try (Statement stmt = conn.createStatement()) {
                        boolean isResultSet = stmt.execute(sqlExecuted);
                        long elapsed = System.currentTimeMillis() - start;
                        if (isResultSet) {
                            try (ResultSet rs = stmt.getResultSet()) {
                                ResultSetMetaData meta = rs.getMetaData();
                                int colCount = meta.getColumnCount();
                                columnNames = new ArrayList<>(colCount);
                                for (int i = 1; i <= colCount; i++) {
                                    columnNames.add(meta.getColumnLabel(i));
                                }
                                rows = new ArrayList<>();
                                int rowCount = 0;
                                int maxRows = 5000;
                                while (rs.next() && rowCount < maxRows) {
                                    String[] row = new String[colCount];
                                    for (int i = 0; i < colCount; i++) {
                                        String val = rs.getString(i + 1);
                                        row[i] = (val != null) ? val : "";
                                    }
                                    rows.add(row);
                                    rowCount++;
                                }
                                message = String.format("查询成功，返回 %d 行，耗时 %dms%s",
                                        rowCount, elapsed,
                                        rowCount >= maxRows ? "（已达到最大行数限制）" : "");
                            }
                        } else {
                            int affected = stmt.getUpdateCount();
                            message = String.format("执行成功，影响行数: %d，耗时 %dms",
                                    affected, elapsed);
                        }
                    } finally {
                        conn.close();
                    }
                } catch (Exception ex) {
                    Throwable t = ex;
                    if (ex.getCause() != null) {
                        t = ex.getCause();
                    }
                    message = "执行失败: " + t.getMessage();
                }
                return null;
            }

            @Override
            protected void done() {
                runBtn.setEnabled(true);
                importRunBtn.setEnabled(true);
                progress.setVisible(false);
                msgArea.setText(message == null ? "" : message);

                if (columnNames != null && rows != null) {
                    DefaultTableModel model = new DefaultTableModel(
                            columnNames.toArray(new String[0]), 0);
                    for (String[] row : rows) {
                        model.addRow(row);
                    }
                    resultTable.setModel(model);
                }
            }
        }.execute();
    }

    private void clearResultTable() {
        resultTable.setModel(new DefaultTableModel());
    }
}
