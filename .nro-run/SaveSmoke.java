import com.girlkun.database.GirlkunDB;
import com.girlkun.jdbc.daos.GodGK;
import com.girlkun.jdbc.daos.PlayerDAO;
import com.girlkun.models.player.Player;
import com.girlkun.server.Manager;
import com.girlkun.services.MapService;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.Statement;

public class SaveSmoke {
    public static void main(String[] args) throws Exception {
        try {
            Manager.gI();
            checkSave();
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
    private static void checkSave() throws Exception {
        String schema = "nro_save_smoke_" + System.currentTimeMillis();
        Field field = GirlkunDB.class.getDeclaredField("ds");
        field.setAccessible(true);
        HikariDataSource original = (HikariDataSource) field.get(null);
        try (Connection connection = original.getConnection(); Statement sql = connection.createStatement()) {
            sql.execute("CREATE DATABASE " + schema);
            try {
                sql.execute("CREATE TABLE " + schema + ".player LIKE nro.player");
                sql.executeUpdate("INSERT INTO " + schema + ".player SELECT * FROM nro.player WHERE id=4");
                HikariConfig config = new HikariConfig();
                config.setJdbcUrl(original.getJdbcUrl().replace("/nro", "/" + schema));
                config.setUsername(original.getUsername());
                config.setPassword(original.getPassword());
                try (HikariDataSource isolated = new HikariDataSource(config)) {
                    field.set(null, isolated);
                    Player player = GodGK.loadById(4);
                    if (player == null || !player.iDMark.isLoadedAllDataPlayer()) throw new AssertionError("Player load failed");
                    player.zone = MapService.gI().getMapById(1).zones.get(0);
                    player.location.x = 423;
                    player.location.y = 336;
                    player.inventory.gold = 12345;
                    player.playerTask.taskMain.index = 1;
                    PlayerDAO.updatePlayer(player);
                    Player reloaded = GodGK.loadById(4);
                    if (reloaded == null || reloaded.zone.map.mapId != 1 || reloaded.location.x != 423
                            || reloaded.inventory.gold != 12345 || reloaded.playerTask.taskMain.index != 1) {
                        throw new AssertionError("Reload did not preserve quest, gold and position");
                    }
                    System.out.println("SAVE_SMOKE quest=true gold=true location=true");
                }
            } finally {
                field.set(null, original);
                sql.execute("DROP DATABASE " + schema);
            }
        }
    }
}
