import com.girlkun.models.map.ItemMap;
import com.girlkun.models.map.WayPoint;
import com.girlkun.models.map.Zone;
import com.girlkun.models.mob.Mob;
import com.girlkun.models.player.QuestBot;
import com.girlkun.server.Manager;
import com.girlkun.services.InventoryServiceNew;
import com.girlkun.services.MapService;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class FreeBotSmoke {
    public static void main(String[] args) {
        try {
            Manager.gI();
            Zone zone = MapService.gI().getMapById(1).zones.get(2);
            QuestBot bot = QuestBot.createStarterCompanion(zone, "Test", 0, 1);
            zone.addQuestBot(bot);
            Mob mob = zone.mobs.get(0);
            bot.location.x = mob.location.x;
            bot.location.y = mob.location.y;
            long startingPower = bot.nPoint.power;
            double startingHp = mob.point.hp;
            Method attack = QuestBot.class.getDeclaredMethod("attack", Mob.class);
            attack.setAccessible(true);
            attack.invoke(bot, mob);
            if (mob.point.hp >= startingHp || bot.nPoint.power <= startingPower) throw new AssertionError("Normal skill did not damage or award progress");
            bot.gainTraining(500_000);
            if (bot.nPoint.power <= 340_000) throw new AssertionError("Old bot cap still applies");
            ItemMap item = new ItemMap(zone, 73, 1, bot.location.x, bot.location.y, bot.id);
            Method loot = QuestBot.class.getDeclaredMethod("pickOwnLoot");
            loot.setAccessible(true);
            if (!((Boolean) loot.invoke(bot)) || InventoryServiceNew.gI().findItemBag(bot, 73) == null || zone.findQuestBotLoot(bot) != null) {
                throw new AssertionError("Bot did not pick up and keep its own item");
            }
            bot.injured(null, bot.nPoint.hpMax * 10, true, true);
            if (!bot.isDie()) throw new AssertionError("Bot should be able to die");
            Field respawnAt = QuestBot.class.getDeclaredField("respawnAt");
            respawnAt.setAccessible(true);
            respawnAt.setLong(bot, 0);
            bot.updateInZone(zone);
            if (bot.isDie()) throw new AssertionError("Bot did not respawn");
            Method travel = QuestBot.class.getDeclaredMethod("travelTo", int.class);
            travel.setAccessible(true);
            for (WayPoint exit : zone.map.wayPoints) {
                if (!exit.isOffline && QuestBot.isPublicMap(MapService.gI().getMapById(exit.goMap))) {
                    bot.location.x = (exit.minX + exit.maxX) / 2;
                    if (!((Boolean) travel.invoke(bot, exit.goMap)) || bot.zone.map.mapId != exit.goMap) {
                        throw new AssertionError("Bot did not cross the gate");
                    }
                    System.out.println("FREE_BOT_SMOKE skill=true loot=true death=true respawn=true travel=true oldCapRemoved=true");
                    System.exit(0);
                }
            }
            throw new AssertionError("Test map had no public gate");
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }
}
