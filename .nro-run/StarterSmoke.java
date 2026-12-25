import com.girlkun.models.map.Zone;
import com.girlkun.models.player.QuestBot;
import com.girlkun.server.Manager;
import com.girlkun.services.MapService;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StarterSmoke {
    public static void main(String[] args) throws Exception {
        try {
            Manager.gI();
            Method spawn = Zone.class.getDeclaredMethod("ensureStarterCompanions");
            spawn.setAccessible(true);
            Field bots = Zone.class.getDeclaredField("questBots");
            bots.setAccessible(true);
            Set<Long> ids = new HashSet<>();
            for (int mapId : new int[]{0, 1, 7, 8, 14, 15}) {
                Zone zone = MapService.gI().getMapById(mapId).zones.get(1);
                spawn.invoke(zone);
                spawn.invoke(zone);
                List<?> companions = (List<?>) bots.get(zone);
                if (companions.size() != 4 || !zone.getPlayers().isEmpty()) {
                    throw new AssertionError("Invalid starter population in map " + mapId);
                }
                for (Object entry : companions) {
                    QuestBot bot = (QuestBot) entry;
                    if (!ids.add(bot.id) || bot.zone != zone || bot.name.startsWith("[Bot]")) {
                        throw new AssertionError("Invalid starter bot in map " + mapId);
                    }
                }
            }
            System.out.println("STARTER_SMOKE maps=6 bots=24 no_duplicates=true");
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
}

