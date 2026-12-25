import com.girlkun.models.map.Zone;
import com.girlkun.models.mob.Mob;
import com.girlkun.models.player.QuestBot;
import com.girlkun.server.Manager;
import com.girlkun.services.MapService;
import com.girlkun.services.Service;
import java.lang.reflect.Method;

public class ProgressionSmoke {
    public static void main(String[] args) {
        try {
            Manager.gI();
            Zone zone = MapService.gI().getMapById(1).zones.get(1);
            QuestBot bot = QuestBot.createStarterCompanion(zone, "Test", 0, 2);
            Method attack = QuestBot.class.getDeclaredMethod("attack", Mob.class);
            attack.setAccessible(true);
            long originalPower = bot.nPoint.power;
            double originalHp = bot.nPoint.hpMax;
            Mob mob = zone.mobs.get(0);
            attack.invoke(bot, mob);
            if (bot.nPoint.power <= originalPower || bot.nPoint.tiemNang <= 0) {
                throw new AssertionError("Attack did not earn power and potential");
            }
            int originalLevel = Service.gI().getCurrLevel(bot);
            bot.gainTraining(15_000);
            if (Service.gI().getCurrLevel(bot) <= originalLevel || bot.nPoint.hpMax <= originalHp) {
                throw new AssertionError("Level-up did not increase max HP");
            }
            bot.gainTraining(Long.MAX_VALUE);
            if (bot.nPoint.power != 340_000) {
                throw new AssertionError("Training power limit was not applied");
            }
            System.out.println("PROGRESSION_SMOKE attack=true potential=true level=true hp=true cap=true");
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
}
