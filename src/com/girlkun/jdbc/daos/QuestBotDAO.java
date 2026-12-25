package com.girlkun.jdbc.daos;

import com.girlkun.database.GirlkunDB;
import com.girlkun.models.player.QuestBot;
import com.girlkun.utils.Logger;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

public final class QuestBotDAO {
    private static final QuestBotDAO INSTANCE = new QuestBotDAO();
    private static final String INSERT = "INSERT INTO quest_bot (bot_id, state) VALUES (?, ?) "
            + "ON DUPLICATE KEY UPDATE ";
    private final Path backup = Paths.get("data", "backup", "quest-bots.json").toAbsolutePath();
    private JSONObject saved = new JSONObject();

    private QuestBotDAO() {
    }

    public static QuestBotDAO gI() {
        return INSTANCE;
    }

    public JSONObject stateFor(int id) {
        return (JSONObject) saved.get(Integer.toString(id));
    }

    public void load() {
        try (Connection connection = GirlkunDB.getConnection()) {
            createTable(connection);
            restoreMissing(connection, backup);
            saved = readAll(connection);
        } catch (SQLException | IOException | ParseException ex) {
            throw new IllegalStateException("Không thể nạp dữ liệu bot", ex);
        }
    }

    public void startSaving() {
        save();
        Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Save quest bots");
            thread.setDaemon(true);
            return thread;
        }).scheduleWithFixedDelay(this::save, 30, 30, TimeUnit.SECONDS);
        Runtime.getRuntime().addShutdownHook(new Thread(this::save, "Save quest bots on shutdown"));
    }

    private synchronized void save() {
        List<QuestBot> bots = QuestBot.activeBots();
        if (bots.isEmpty()) {
            return;
        }
        JSONObject states = new JSONObject();
        for (QuestBot bot : bots) {
            states.put(Integer.toString((int) bot.id), bot.snapshot());
        }
        try (Connection connection = GirlkunDB.getConnection()) {
            writeAll(connection, states, "state = VALUES(state)");
            writeBackup(backup, readAll(connection));
        } catch (SQLException | IOException | ParseException ex) {
            Logger.logException(QuestBotDAO.class, ex, "Không thể lưu dữ liệu bot");
        }
    }

    static void createTable(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS quest_bot ("
                    + "bot_id INT NOT NULL PRIMARY KEY, state JSON NOT NULL) ENGINE=InnoDB");
        }
    }

    static void restoreMissing(Connection connection, Path path) throws SQLException, IOException, ParseException {
        if (!Files.notExists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                JSONObject states = (JSONObject) new JSONParser().parse(reader);
                writeAll(connection, states, "bot_id = VALUES(bot_id)");
            }
        }
    }

    static JSONObject readAll(Connection connection) throws SQLException, ParseException {
        JSONObject result = new JSONObject();
        JSONParser parser = new JSONParser();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT bot_id, state FROM quest_bot")) {
            while (rows.next()) {
                result.put(Integer.toString(rows.getInt(1)), parser.parse(rows.getString(2)));
            }
        }
        return result;
    }

    static void writeAll(Connection connection, JSONObject states, String onDuplicate) throws SQLException {
        connection.setAutoCommit(false);
        try (PreparedStatement statement = connection.prepareStatement(INSERT + onDuplicate)) {
            for (Object key : states.keySet()) {
                statement.setInt(1, Integer.parseInt((String) key));
                statement.setString(2, ((JSONObject) states.get(key)).toJSONString());
                statement.addBatch();
            }
            statement.executeBatch();
            connection.commit();
        } catch (SQLException | RuntimeException ex) {
            connection.rollback();
            throw ex;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    static void writeBackup(Path path, JSONObject states) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "quest-bots-", ".tmp");
        try {
            Files.write(temporary, states.toJSONString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
