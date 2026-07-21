package com.dmadmin.ui;

import com.dmadmin.exception.DmAdminException;
import com.dmadmin.model.DbConnectionProfile;
import com.dmadmin.service.ConnectionManagementService;
import com.dmadmin.util.SwingComponents;

import javax.swing.*;
import java.awt.*;
import java.io.File;

/**
 * 连接设定：注册 HikariCP 池并测试连接。
 */
public class ConnectionPanel extends JPanel {

    private final JTextField fieldHost = new JTextField("127.0.0.1", 20);
    private final JTextField fieldPort = new JTextField("5236", 8);
    private final JTextField fieldUser = new JTextField("SYSDBA", 20);
    private final JPasswordField fieldPass = new JPasswordField(20);
    private final JTextField fieldDmHome = new JTextField(32);
    private final JButton btnDmHome = new JButton("选择");
    private final ConnectionManagementService connService;
    private final SessionState session;
    private Runnable onConnected;
    private Runnable onDisconnected;

    /**
     * @param connService 连接服务
     * @param session     共用连接 ID
     */
    public ConnectionPanel(ConnectionManagementService connService, SessionState session) {
        this.connService = connService;
        this.session = session;
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        setLayout(new BorderLayout(0, 16));

        add(buildFormPanel(), BorderLayout.CENTER);
        add(buildButtonPanel(), BorderLayout.SOUTH);

        btnDmHome.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("选择达梦数据库安装根目录");
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setAcceptAllFileFilterUsed(false);
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                fieldDmHome.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
    }

    /**
     * 注册连接成功后的回调（用于解锁其他功能页签）。
     */
    public void setOnConnected(Runnable callback) {
        this.onConnected = callback;
    }

    /**
     * 注册连接失败后的回调（用于重新锁定其他功能页签）。
     */
    public void setOnDisconnected(Runnable callback) {
        this.onDisconnected = callback;
    }

    private void fireConnected() {
        if (onConnected != null) {
            SwingUtilities.invokeLater(onConnected);
        }
    }

    private void fireDisconnected() {
        if (onDisconnected != null) {
            SwingUtilities.invokeLater(onDisconnected);
        }
    }

    private JPanel buildFormPanel() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createTitledBorder("数据库连接配置"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(form, gbc, 0, "主机", fieldHost);
        addRow(form, gbc, 1, "端口", fieldPort);
        addRow(form, gbc, 2, "使用者", fieldUser);
        addRow(form, gbc, 3, "密码", SwingComponents.createPasswordPanel(fieldPass));

        JPanel dmHomePanel = new JPanel(new BorderLayout(4, 0));
        dmHomePanel.add(fieldDmHome, BorderLayout.CENTER);
        dmHomePanel.add(btnDmHome, BorderLayout.EAST);
        addRow(form, gbc, 4, "达梦安装目录", dmHomePanel);

        return form;
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, JComponent field) {
        SwingComponents.addFormRow(form, gbc, row, label, field);
    }

    private JPanel buildButtonPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 8));

        JButton regBtn = new JButton("连接数据库");
        regBtn.addActionListener(e -> onRegister());

        JButton testBtn = new JButton("测试连接");
        testBtn.addActionListener(e -> onTest());

        panel.add(regBtn);
        panel.add(testBtn);
        return panel;
    }

    private void onRegister() {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                DbConnectionProfile p = readProfile();
                connService.registerConnection(p);
                session.setConnectionId(p.getId());
                session.setConnectionProfile(p);
                session.setDmHomePath(fieldDmHome.getText().trim());
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    msg("已注册连接池。", false);
                    fireConnected();
                } catch (Exception ex) {
                    msg("注册失败：\n" + rootCause(ex), true);
                    fireDisconnected();
                }
            }
        }.execute();
    }

    private void onTest() {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                DbConnectionProfile p = readProfile();
                connService.registerConnection(p);
                session.setConnectionId(p.getId());
                session.setConnectionProfile(p);
                session.setDmHomePath(fieldDmHome.getText().trim());
                connService.testConnection(p.getId());
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    msg("连接测试成功。", false);
                    fireConnected();
                } catch (Exception ex) {
                    msg("连接测试失败：\n" + rootCause(ex), true);
                    fireDisconnected();
                }
            }
        }.execute();
    }

    private DbConnectionProfile readProfile() throws NumberFormatException {
        String host = fieldHost.getText().trim();
        int port = Integer.parseInt(fieldPort.getText().trim());
        String user = fieldUser.getText().trim();
        String autoId = user + "@" + host + ":" + port;
        return new DbConnectionProfile(
                autoId,
                host,
                port,
                user,
                new String(fieldPass.getPassword()));
    }

    private void msg(String text, boolean error) {
        SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(this, text, "连接",
                        error ? JOptionPane.ERROR_MESSAGE : JOptionPane.INFORMATION_MESSAGE));
    }

    private static String rootCause(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null && c.getCause() != c) {
            c = c.getCause();
        }
        if (c instanceof DmAdminException) {
            return c.getMessage();
        }
        return c.getMessage() != null ? c.getMessage() : c.getClass().getSimpleName();
    }
}
