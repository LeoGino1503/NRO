import com.girlkun.models.map.Map;
import com.girlkun.models.player.QuestBot;
import com.girlkun.server.Manager;
import java.lang.reflect.Field;
import java.util.List;
public class BotSmoke {
    public static void main(String[] args) throws Exception {
        Manager.gI();
        Field botField = com.girlkun.models.map.Zone.class.getDeclaredField("questBots");
        botField.setAccessible(true);
        int maps = 0;
        int botCount = 0;
        int quests = 0;
        int advanced = 0;
        for (Map map : Manager.MAPS) {
            if (QuestBot.isPublicMap(map)) {
                maps++;
                List<?> bots = (List<?>) botField.get(map.zones.get(0));
                botCount += bots.size();
                for (Object value : bots) {
                    if (((QuestBot) value).playerTask.taskMain != null) quests++;
                }
            }
        }
        if (maps == 0 || botCount != maps || quests == 0) throw new AssertionError("Invalid bot population: " + maps + "/" + botCount + "/" + quests);
        Thread.sleep(22000);
        for (Map map : Manager.MAPS) {
            if (QuestBot.isPublicMap(map)) {
                for (Object value : (List<?>) botField.get(map.zones.get(0))) {
                    QuestBot bot = (QuestBot) value;
                    if (bot.playerTask.taskMain != null && bot.playerTask.taskMain.index > (bot.playerTask.taskMain.id == 7 ? 1 : 0)) advanced++;
                }
            }
        }
        System.out.println("BOT_SMOKE maps=" + maps + " bots=" + botCount + " storyQuests=" + quests + " advanced=" + advanced);
        System.exit(advanced > 0 ? 0 : 1);
    }
}
