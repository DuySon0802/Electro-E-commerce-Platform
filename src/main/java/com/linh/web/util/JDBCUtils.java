package com.linh.web.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class JDBCUtils {

    // serverTimezone phải trùng múi giờ của MySQL server (giờ Việt Nam); để UTC thì mọi thời gian đọc ra bị lệch 7 giờ.
    private static final String DEFAULT_DB_URL =
            "jdbc:mysql://localhost:3306/cellphoneS?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh";
    private static final String DEFAULT_DB_USER = "root";

    private static final String DB_URL = getConfig("DB_URL", DEFAULT_DB_URL);
    private static final String USER = getConfig("DB_USER", DEFAULT_DB_USER);
    // Không ghi mật khẩu trong code: đặt DB_PASSWORD trong application.properties (đã gitignore)
    // hoặc biến môi trường / -DDB_PASSWORD=...
    private static final String PASSWORD = getConfig("DB_PASSWORD", "");

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("MySQL Driver not found", e);
        }
    }

    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(DB_URL, USER, PASSWORD);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Thứ tự đọc cấu hình: biến môi trường -> System property (-DKEY=...) ->
     * file classpath "application.properties" (src/main/resources, đã được gitignore).
     */
    private static String getConfig(String key, String defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            value = System.getProperty(key);
        }
        if (value == null || value.isBlank()) {
            value = fileProperties().getProperty(key);
        }
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    private static Properties fileProperties() {
        Properties props = new Properties();
        try (InputStream in = JDBCUtils.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.err.println("[JDBCUtils] Cannot read application.properties: " + e.getMessage());
        }
        return props;
    }
}
