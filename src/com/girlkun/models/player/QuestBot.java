package com.girlkun.models.player;

import com.girlkun.consts.ConstMap;
import com.girlkun.consts.ConstMob;
import com.girlkun.jdbc.daos.QuestBotDAO;
import com.girlkun.models.item.Item;
import com.girlkun.models.map.ItemMap;
import com.girlkun.models.map.Map;
import com.girlkun.models.map.WayPoint;
import com.girlkun.models.map.Zone;
import com.girlkun.models.mob.Mob;
import com.girlkun.models.npc.Npc;
import com.girlkun.models.skill.Skill;
import com.girlkun.models.shop.ItemShop;
import com.girlkun.models.shop.Shop;
import com.girlkun.models.shop.TabShop;
import com.girlkun.models.task.TaskMain;
import com.girlkun.models.task.SubTaskMain;
import com.girlkun.network.io.Message;
import com.girlkun.server.Manager;
import com.girlkun.services.MapService;
import com.girlkun.services.InventoryServiceNew;
import com.girlkun.services.ItemMapService;
import com.girlkun.services.ItemService;
import com.girlkun.services.Service;
import com.girlkun.services.SkillService;
import com.girlkun.services.TaskService;
import com.girlkun.utils.SkillUtil;
import com.girlkun.utils.Util;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;

public final class QuestBot extends Player {
    private static final int[] SKILLS = {Skill.DRAGON, Skill.DEMON, Skill.GALICK};
    private static final int[] RANGED_SKILLS = {Skill.KAMEJOKO, Skill.MASENKO, Skill.ANTOMIC};
    private static final int MOB_EXPERIENCE_MULTIPLIER = 4;
    private static final long STARTING_POWER = 3_000_000L;
    private static final int TRAINING_LEVEL_MARGIN = 2;
    private static final int TRAINING_MAX_HITS = 30;
    private static final int TRAINING_SEARCH_DISTANCE = 3;
    private static final String[] EQUIPMENT_SHOPS = {"BUNMA", "DENDE", "APPULE"};
    private static final java.util.Map<Integer, QuestBot> ACTIVE_BOTS = new ConcurrentHashMap<>();
    private final boolean[] shopEquipment = new boolean[5];
    private final Zone home;
    private final boolean localCompanion;
    private static final String[] LOCAL_NAMES = {"Lam", "Trà", "Phong", "Hạ", "Tùng", "Minh", "Linh", "An"};
    private final int patrolCenter;
    private final Skill meleeSkill;
    private final Skill rangedSkill;
    private int patrolX;
    private int localMobIndex;
    private int attackCount;
    private Zone trainingDestination;
    private long nextAction;
    private long nextTrainingSearch;
    private long respawnAt;
    private long nextDuel;
    private QuestBot duelOpponent;

    public QuestBot(Zone home) {
        this(home, "Lữ hành " + home.map.mapId, home.map.mapWidth / 2, 0, true);
    }

    public static QuestBot createStarterCompanion(Zone zone, String name, int index, int count) {
        int x = zone.map.mapWidth * (index + 1) / (count + 1);
        QuestBot bot = new QuestBot(zone, name, x, index + 1, false);
        bot.localMobIndex = index;
        bot.nextAction = System.currentTimeMillis() + index * 150L;
        return bot;
    }

    public static QuestBot createLocalCompanion(Zone zone, int index) {
        int slot = index + 5;
        int code = spawnId(zone, slot) & 0x1fffffff;
        String name = LOCAL_NAMES[code % LOCAL_NAMES.length] + Integer.toString(code / LOCAL_NAMES.length, 36);
        int x = zone.map.mapWidth * (index + 1) / 5;
        QuestBot bot = new QuestBot(zone, name, x, slot, false);
        bot.localMobIndex = index;
        return bot;
    }

    public void chooseCostume(List<QuestBot> neighbors) {
        chooseCostume(this, neighbors);
        chooseCostume(pet, neighbors);
    }

    private void chooseCostume(Player wearer, List<QuestBot> neighbors) {
        List<com.girlkun.models.Template.ItemTemplate> choices = Manager.ITEM_TEMPLATES;
        for (int offset = 0; offset < choices.size(); offset++) {
            int index = Math.floorMod((int) wearer.id * 7919 + offset, choices.size());
            com.girlkun.models.Template.ItemTemplate outfit = choices.get(index);
            if (outfit.type != 5 || outfit.head <= 0 || outfit.body <= 0 || outfit.leg <= 0
                    || outfit.strRequire > wearer.nPoint.power || (outfit.gender != 3 && outfit.gender != wearer.gender)) {
                continue;
            }
            boolean taken = wearer == pet && matchesCostume(this, outfit);
            for (QuestBot other : neighbors) {
                if (matchesCostume(other, outfit) || matchesCostume(other.pet, outfit)) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                wearer.inventory.itemsBody.set(5, ItemService.gI().createNewItem(outfit.id));
                return;
            }
        }
    }

    private boolean matchesCostume(Player character, com.girlkun.models.Template.ItemTemplate outfit) {
        return character.getHead() == outfit.head && character.getBody() == outfit.body
                && character.getLeg() == outfit.leg;
    }

    private QuestBot(Zone home, String name, int x, int spawnSlot, boolean storyQuest) {
        this.home = home;
        this.localCompanion = spawnSlot >= 5;
        this.patrolCenter = x;
        // Reserve positive IDs by home map, zone and spawn slot for saved friendships.
        this.id = spawnId(home, spawnSlot);
        this.gender = home.map.planetId >= 0 && home.map.planetId < 3
                ? home.map.planetId : (byte) (home.map.mapId % 3);
        if (spawnSlot > 0) {
            this.gender = (byte) ((spawnSlot - (localCompanion ? 5 : 1)) % 3);
        }
        this.name = name;
        this.nPoint.hpg = 200;
        this.nPoint.mpg = 180;
        this.nPoint.dameg = 24;
        this.nPoint.power = STARTING_POWER;
        int levels = Service.gI().getCurrLevel(this) - 1;
        this.nPoint.hpg += 35L * levels;
        this.nPoint.mpg += 20L * levels;
        this.nPoint.dameg += 8L * levels;
        this.nPoint.stamina = this.nPoint.maxStamina = 1000;
        this.head = (short) (gender * 3);
        this.meleeSkill = SkillUtil.createSkill(SKILLS[gender], 1);
        this.rangedSkill = SkillUtil.createSkill(RANGED_SKILLS[gender], 1);
        configureCombatSkills(this, meleeSkill, rangedSkill);
        fillInventory(inventory.itemsBody, 12);
        fillInventory(inventory.itemsBag, 20);
        fillInventory(inventory.itemsBox, 20);
        createDisciple();
        this.zone = home;
        this.location.x = x;
        this.location.y = home.map.yPhysicInTop(location.x, 0);
        if (storyQuest) {
            startQuest();
        }
        JSONObject state = QuestBotDAO.gI().stateFor((int) id);
        if (state != null) {
            restore(state);
        }
        this.patrolX = location.x;
        positionDisciple();
        equipAvailableGear();
        nPoint.calPoint();
        nPoint.setFullHpMp();
        scheduleTrainingSearch(System.currentTimeMillis());
        nextDuel = System.currentTimeMillis() + ThreadLocalRandom.current().nextLong(20_000, 60_001);
    }

    public static int spawnId(Zone home, int slot) {
        return 0x60000000 | (home.map.mapId << 14) | (home.zoneId << 4) | slot;
    }

    public static List<QuestBot> activeBots() {
        return new ArrayList<>(ACTIVE_BOTS.values());
    }

    public synchronized JSONObject snapshot() {
        JSONObject state = new JSONObject();
        state.put("power", nPoint.power);
        state.put("potential", nPoint.tiemNang);
        state.put("baseHp", nPoint.hpg);
        state.put("baseMp", nPoint.mpg);
        state.put("baseDamage", nPoint.dameg);
        state.put("gold", inventory.gold);
        state.put("gem", inventory.gem);
        state.put("ruby", inventory.ruby);
        state.put("coupon", inventory.coupon);
        state.put("event", inventory.event);
        state.put("body", saveItems(inventory.itemsBody));
        state.put("bag", saveItems(inventory.itemsBag));
        int shopSlots = 0;
        for (int slot = 0; slot < shopEquipment.length; slot++) {
            if (shopEquipment[slot]) {
                shopSlots |= 1 << slot;
            }
        }
        state.put("shopSlots", shopSlots);
        state.put("map", zone.map.mapId);
        state.put("zone", zone.zoneId);
        state.put("x", location.x);
        state.put("y", location.y);
        TaskMain task = playerTask.taskMain;
        if (task != null) {
            state.put("task", task.id);
            state.put("step", task.index);
            state.put("count", task.subTasks.get(task.index).count);
        }
        state.put("disciplePower", pet.nPoint.power);
        state.put("disciplePotential", pet.nPoint.tiemNang);
        return state;
    }

    private void restore(JSONObject state) {
        long savedPower = number(state, "power", STARTING_POWER);
        nPoint.power = Math.max(STARTING_POWER, savedPower);
        nPoint.tiemNang = number(state, "potential", 0);
        nPoint.hpg = number(state, "baseHp", nPoint.hpg);
        nPoint.mpg = number(state, "baseMp", nPoint.mpg);
        nPoint.dameg = number(state, "baseDamage", nPoint.dameg);
        inventory.gold = number(state, "gold", 0);
        inventory.gem = (int) number(state, "gem", 0);
        inventory.ruby = (int) number(state, "ruby", 0);
        inventory.coupon = (int) number(state, "coupon", 0);
        inventory.event = (int) number(state, "event", 0);
        restoreItems(state, "body", inventory.itemsBody);
        restoreItems(state, "bag", inventory.itemsBag);
        int shopSlots = (int) number(state, "shopSlots", 0);
        for (int slot = 0; slot < shopEquipment.length; slot++) {
            shopEquipment[slot] = (shopSlots & (1 << slot)) != 0;
        }
        int mapId = (int) number(state, "map", home.map.mapId);
        Map map = MapService.gI().getMapById(mapId);
        int zoneId = (int) number(state, "zone", home.zoneId);
        if ((!localCompanion || map == home.map && zoneId == home.zoneId) && isPublicMap(map)
                && zoneId >= 0 && zoneId < map.zones.size() && map.zones.get(zoneId).questBotCount() < 4) {
            zone = map.zones.get(zoneId);
            location.x = Math.max(0, Math.min(map.mapWidth - 1, (int) number(state, "x", location.x)));
            location.y = (int) number(state, "y", map.yPhysicInTop(location.x, 0));
        }
        int taskId = (int) number(state, "task", -1);
        if (taskId >= 0) {
            TaskMain task = TaskService.gI().getTaskMainById(this, taskId);
            int step = (int) number(state, "step", 0);
            if (task != null && task.id == taskId && step >= 0 && step < task.subTasks.size()) {
                task.index = step;
                task.subTasks.get(step).count = (short) number(state, "count", 0);
                playerTask.taskMain = task;
            }
        }
        pet.nPoint.power = number(state, "disciplePower", pet.nPoint.power);
        pet.nPoint.tiemNang = number(state, "disciplePotential", 0);
        updateDiscipleStats();
    }

    private static long number(JSONObject state, String key, long fallback) {
        Object value = state.get(key);
        return value instanceof Number ? ((Number) value).longValue() : fallback;
    }

    private static JSONArray saveItems(List<Item> items) {
        JSONArray result = new JSONArray();
        for (Item item : items) {
            if (!item.isNotNullItem()) {
                result.add(null);
                continue;
            }
            JSONArray options = new JSONArray();
            for (Item.ItemOption option : item.itemOptions) {
                options.add(Arrays.asList(option.optionTemplate.id, option.param));
            }
            result.add(Arrays.asList(item.template.id, item.quantity, item.createTime, options));
        }
        return result;
    }

    private static void restoreItems(JSONObject state, String key, List<Item> items) {
        Object value = state.get(key);
        if (!(value instanceof JSONArray)) {
            return;
        }
        JSONArray slots = (JSONArray) value;
        for (int i = 0; i < Math.min(slots.size(), items.size()); i++) {
            if (slots.get(i) == null) {
                continue;
            }
            JSONArray data = (JSONArray) slots.get(i);
            int id = ((Number) data.get(0)).intValue();
            if (id < 0 || id >= Manager.ITEM_TEMPLATES.size()) {
                continue;
            }
            Item item = ItemService.gI().createNewItem((short) id, ((Number) data.get(1)).intValue());
            item.createTime = ((Number) data.get(2)).longValue();
            for (Object entry : (JSONArray) data.get(3)) {
                JSONArray option = (JSONArray) entry;
                int optionId = ((Number) option.get(0)).intValue();
                if (optionId >= 0 && optionId < Manager.ITEM_OPTION_TEMPLATES.size()) {
                    item.itemOptions.add(new Item.ItemOption(optionId, ((Number) option.get(1)).intValue()));
                }
            }
            items.set(i, item);
        }
    }

    private void createDisciple() {
        pet = new Pet(this);
        pet.id = -id;
        pet.name = "$Đệ tử " + name;
        pet.gender = gender;
        pet.status = Pet.ATTACK;
        pet.nPoint.power = 1_500_000;
        pet.nPoint.maxStamina = pet.nPoint.stamina = 1000;
        configureCombatSkills(pet, SkillUtil.createSkill(SKILLS[gender], 1),
                SkillUtil.createSkill(RANGED_SKILLS[gender], 1));
        fillInventory(pet.inventory.itemsBody, 12);
        updateDiscipleStats();
    }

    private void configureCombatSkills(Player fighter, Skill melee, Skill ranged) {
        fighter.playerSkill.skills.add(melee);
        fighter.playerSkill.skills.add(ranged);
        fighter.playerSkill.skillSelect = melee;
        int extraId = gender == 0 ? Skill.KAIOKEN : Skill.LIEN_HOAN;
        if (gender == 2) {
            return;
        }
        for (com.girlkun.models.skill.NClass race : Manager.NCLASS) {
            com.girlkun.models.Template.SkillTemplate extra = race.getSkillTemplate(extraId);
            if (extra != null && !extra.skillss.isEmpty()) {
                fighter.playerSkill.skills.add(new Skill(extra.skillss.get(0)));
                return;
            }
        }
    }

    private boolean selectCombatSkill(Player fighter, boolean preferRanged, int distance) {
        SkillService service = SkillService.gI();
        List<Skill> skills = fighter.playerSkill.skills;
        int[] order = preferRanged ? new int[]{1, 2, 0} : new int[]{2, 0, 1};
        for (int index : order) {
            if (index >= skills.size() || distance > (index == 1
                    ? Skill.RANGE_ATTACK_CHIEU_CHUONG : Skill.RANGE_ATTACK_CHIEU_DAM)) {
                continue;
            }
            Skill selected = skills.get(index);
            for (Skill level : selected.template.skillss) {
                if (level.powRequire <= fighter.nPoint.power && level.point > selected.point) {
                    Skill upgrade = new Skill(level);
                    upgrade.lastTimeUseThisSkill = selected.lastTimeUseThisSkill;
                    selected = upgrade;
                }
            }
            skills.set(index, selected);
            fighter.playerSkill.skillSelect = selected;
            if (selected.powRequire <= fighter.nPoint.power
                    && (selected.template.id != Skill.KAIOKEN || fighter.nPoint.hp > fighter.nPoint.hpMax / 2)
                    && service.canUseSkillWithMana(fighter) && service.canUseSkillWithCooldown(fighter)) {
                return true;
            }
        }
        return false;
    }

    private void updateDiscipleStats() {
        int level = Service.gI().getCurrLevel(pet);
        pet.nPoint.hpg = 100 + level * 25L;
        pet.nPoint.mpg = 100 + level * 15L;
        pet.nPoint.dameg = 15 + level * 6L;
        pet.nPoint.calPoint();
        pet.nPoint.setFullHpMp();
    }

    private void positionDisciple() {
        pet.zone = zone;
        pet.location.x = Math.max(0, location.x - 24);
        pet.location.y = location.y;
    }

    public void register() {
        positionDisciple();
        ACTIVE_BOTS.put((int) id, this);
    }

    public static QuestBot findById(int id) {
        return ACTIVE_BOTS.get(id);
    }

    private void fillInventory(List<Item> slots, int size) {
        while (slots.size() < size) {
            slots.add(ItemService.gI().createItemNull());
        }
    }

    @Override
    public short getMount() {
        return -1;
    }

    @Override
    public short getFlagBag() {
        return -1;
    }

    private void startQuest() {
        int taskId = -1;
        for (Mob mob : home.mobs) {
            if (mob.tempId == ConstMob.KHUNG_LONG_ME + gender) {
                taskId = 4;
                break;
            }
            if (mob.tempId == ConstMob.THAN_LAN_BAY + gender) {
                taskId = 7;
            }
            if (mob.tempId == ConstMob.MOC_NHAN && taskId == -1) {
                taskId = 1;
            }
        }
        if (taskId >= 0) {
            playerTask.taskMain = TaskService.gI().getTaskMainById(this, taskId);
            if (playerTask.taskMain != null && taskId == 7) {
                playerTask.taskMain.index = 1;
            }
        }
    }

    public synchronized void updateInZone(Zone currentZone) {
        long now = System.currentTimeMillis();
        if (zone != currentZone || now < nextAction || (localCompanion && zone.getPlayers().isEmpty())) {
            return;
        }
        nextAction = now + 900;
        if (isDie()) {
            if (now >= respawnAt) {
                Service.gI().hsChar(this, nPoint.hpMax, nPoint.mpMax);
            }
            return;
        }
        if (!zone.getPlayers().isEmpty() && duel(now)) {
            return;
        }
        if (nPoint.mp < nPoint.mpMax / 4 || nPoint.hp < nPoint.hpMax / 4
                || nPoint.stamina < nPoint.maxStamina / 10) {
            nPoint.addHp(nPoint.hpMax / 3);
            nPoint.addMp(nPoint.mpMax / 3);
            nPoint.stamina = (short) Math.min(nPoint.maxStamina, nPoint.stamina + 100);
            zone.load_Me_To_Another(this);
        }
        if (pickOwnLoot()) {
            equipAvailableGear();
        }
        TaskMain task = playerTask.taskMain;
        if (task != null && task.index < task.subTasks.size() && runQuestStep(task, now)) {
            return;
        }
        if (localCompanion) {
            if (!attackTrainingMob(Service.gI().getCurrLevel(this) + TRAINING_LEVEL_MARGIN)) {
                patrol();
            }
        } else if (!train(now)) {
            patrol();
        }
    }

    private boolean duel(long now) {
        if (duelOpponent == null && now >= nextDuel) {
            duelOpponent = zone.findDuelOpponent(this);
            nextDuel = now + ThreadLocalRandom.current().nextLong(25_000, 60_001);
        }
        QuestBot opponent = duelOpponent;
        if (opponent == null || opponent.zone != zone || opponent.isDie()) {
            duelOpponent = null;
            return false;
        }
        if (Math.abs(location.x - opponent.location.x) > 65) {
            moveToward(opponent.location.x);
        } else {
            int distance = Util.getDistance(this, opponent);
            if (selectCombatSkill(this, ThreadLocalRandom.current().nextBoolean(), distance)) {
                SkillService.gI().attackBetweenBots(this, opponent);
            }
            if (!opponent.isDie() && selectCombatSkill(opponent, ThreadLocalRandom.current().nextBoolean(), distance)) {
                SkillService.gI().attackBetweenBots(opponent, this);
            }
        }
        return true;
    }

    @Override
    protected void setDie(Player attacker) {
        duelOpponent = null;
        nextDuel = System.currentTimeMillis() + 30_000;
        super.setDie(attacker instanceof QuestBot ? null : attacker);
        respawnAt = System.currentTimeMillis() + 8000;
    }

    private boolean pickOwnLoot() {
        ItemMap loot = zone.findQuestBotLoot(this);
        if (loot == null || Math.abs(location.x - loot.x) > 28) {
            return false;
        }
        ItemMapService.gI().pickItem(this, loot.itemMapId, false);
        return true;
    }

    private void equipAvailableGear() {
        InventoryServiceNew inventoryService = InventoryServiceNew.gI();
        boolean changed = false;
        for (int index = 0; index < inventory.itemsBag.size(); index++) {
            Item item = inventory.itemsBag.get(index);
            if (!item.isNotNullItem() || item.template.type < 0 || item.template.type >= shopEquipment.length) {
                continue;
            }
            int slot = item.template.type;
            long required = inventoryService.getEquipmentPower(item.template, item.itemOptions);
            if (canUpgrade(slot, item.template.gender, required)) {
                inventoryService.itemBagToBody(this, index);
                if (shopEquipment[slot]) {
                    inventory.itemsBag.set(index, ItemService.gI().createItemNull());
                }
                shopEquipment[slot] = false;
                changed = true;
            }
        }

        for (Shop shop : Manager.SHOPS) {
            if (!EQUIPMENT_SHOPS[gender].equals(shop.tagName)) {
                continue;
            }
            for (TabShop tab : shop.tabShops) {
                for (ItemShop offer : tab.itemShops) {
                    int slot = offer.temp.type;
                    if (slot < 0 || slot >= shopEquipment.length
                            || !canUpgrade(slot, offer.temp.gender, inventoryService.getEquipmentPower(offer.temp, offer.options))) {
                        continue;
                    }
                    Item current = inventory.itemsBody.get(slot);
                    if (current.isNotNullItem() && !shopEquipment[slot]
                            && !inventoryService.addItemBag(this, current)) {
                        continue;
                    }
                    Item item = ItemService.gI().createNewItem(offer.temp.id);
                    for (Item.ItemOption option : offer.options) {
                        item.itemOptions.add(new Item.ItemOption(option));
                    }
                    inventory.itemsBody.set(slot, item);
                    shopEquipment[slot] = true;
                    changed = true;
                }
            }
        }
        if (changed) {
            nPoint.calPoint();
            if (ACTIVE_BOTS.get((int) id) == this) {
                zone.load_Me_To_Another(this);
            }
        }
    }

    private boolean canUpgrade(int slot, int itemGender, long required) {
        if ((itemGender < 3 && itemGender != gender) || required > nPoint.power) {
            return false;
        }
        Item current = inventory.itemsBody.get(slot);
        return !current.isNotNullItem()
                || required > InventoryServiceNew.gI().getEquipmentPower(current.template, current.itemOptions);
    }

    private boolean train(long now) {
        int maxMobLevel = Service.gI().getCurrLevel(this) + TRAINING_LEVEL_MARGIN;
        if (trainingDestination == zone) {
            trainingDestination = null;
            scheduleTrainingSearch(now);
        }
        if (trainingDestination == null && now >= nextTrainingSearch) {
            trainingDestination = findTrainingZone(maxMobLevel);
            scheduleTrainingSearch(now);
        }
        if (trainingDestination != null) {
            if (trainingDestination.map == zone.map) {
                enterZone(trainingDestination, location.x, location.y);
                trainingDestination = null;
                return true;
            }
            if (travelTo(trainingDestination.map.mapId)) {
                return true;
            }
            trainingDestination = null;
        }
        return attackTrainingMob(maxMobLevel);
    }

    private void scheduleTrainingSearch(long now) {
        nextTrainingSearch = now + ThreadLocalRandom.current().nextLong(15_000, 30_001);
    }

    private Zone findTrainingZone(int maxMobLevel) {
        double best = trainingScore(zone, maxMobLevel) * 1.15;
        Zone bestZone = null;
        Queue<Map> pending = new ArrayDeque<>();
        Set<Integer> visited = new HashSet<>();
        pending.add(zone.map);
        visited.add(zone.map.mapId);
        for (int depth = 0; !pending.isEmpty() && (depth <= TRAINING_SEARCH_DISTANCE || best == 0); depth++) {
            int mapsAtDepth = pending.size();
            for (int i = 0; i < mapsAtDepth; i++) {
                Map candidate = pending.remove();
                for (Zone area : candidate.zones) {
                    if (area == zone || area.isFullPlayer() || area.questBotCount() >= 5) {
                        continue;
                    }
                    double score = trainingScore(area, maxMobLevel) / (1 + 0.05 * depth);
                    if (score > best) {
                        best = score;
                        bestZone = area;
                    }
                }
                for (WayPoint exit : candidate.wayPoints) {
                    Map neighbor = MapService.gI().getMapById(exit.goMap);
                    if (exit.isOffline || !isPublicMap(neighbor) || !visited.add(neighbor.mapId)) {
                        continue;
                    }
                    pending.add(neighbor);
                }
            }
        }
        return bestZone;
    }

    private double trainingScore(Zone trainingZone, int maxMobLevel) {
        double best = 0;
        int available = 0;
        for (Mob mob : trainingZone.mobs) {
            if (!mob.isDie() && canTrainOn(mob, maxMobLevel)) {
                available++;
                best = Math.max(best, trainingValue(mob));
            }
        }
        int rivals = trainingZone.questBotCount() - (trainingZone == zone ? 1 : 0);
        return best * available / (available + Math.max(0, rivals) + 1);
    }

    private double trainingValue(Mob mob) {
        double hp = mob.point.getHpFull();
        double hits = Math.ceil(hp / Math.max(1, nPoint.dame + pet.nPoint.dame));
        return hp * Math.max(1, mob.pTiemNang) * (1 + mob.level * 0.1) / (hits + 2);
    }

    private boolean canTrainOn(Mob mob, int maxMobLevel) {
        if (mob.isMobMe || mob.isSieuQuai() || mob.level > maxMobLevel) {
            return false;
        }
        double hp = mob.point.getHpFull();
        Skill skill = mob.isQuaiBay() ? rangedSkill : meleeSkill;
        double estimatedHit = nPoint.dame * (skill.damage > 0 ? skill.damage : 100) / 100;
        double retaliation = mob.point.dame > 0 ? mob.point.dame : hp * (mob.pDame + 1) / 100;
        return hp > 0 && hp <= estimatedHit * TRAINING_MAX_HITS && retaliation <= nPoint.hpMax / 2;
    }

    private boolean attackTrainingMob(int maxMobLevel) {
        int count = zone.mobs.size();
        int startIndex = localMobIndex;
        Mob target = null;
        double best = 0;
        for (int offset = 0; offset < count; offset++) {
            int index = (startIndex + offset) % count;
            Mob mob = zone.mobs.get(index);
            if (mob.isDie() || !canTrainOn(mob, maxMobLevel)) {
                continue;
            }
            double score = trainingValue(mob) / (1 + Math.abs(location.x - mob.location.x) / 300.0);
            if (score > best) {
                best = score;
                target = mob;
                localMobIndex = index;
            }
        }
        if (target == null) {
            return false;
        }
        approachAndAttack(target);
        return true;
    }

    private boolean runQuestStep(TaskMain task, long now) {
        SubTaskMain step = task.subTasks.get(task.index);
        if (step.npcId >= 0) {
            if (zone.map.mapId != step.mapId) {
                return travelTo(step.mapId);
            }
            for (Npc npc : zone.map.npcs) {
                if (npc.tempId == step.npcId) {
                    if (Math.abs(location.x - npc.cx) > 24) {
                        moveToward(npc.cx);
                        return true;
                    }
                    return TaskService.gI().checkDoneTaskTalkNpc(this, npc);
                }
            }
            return false;
        }
        if (task.id == 5 || (task.id == 10 && task.index == 0)) {
            return train(now);
        }
        if (task.id == 3 && task.index == 0) {
            if (nPoint.tiemNang >= (nPoint.dameg * 100)) {
                nPoint.increasePoint((byte) 2, (short) 1);
                return true;
            }
            return train(now);
        }
        int mobId;
        switch (task.id) {
            case 1:
                mobId = ConstMob.MOC_NHAN;
                break;
            case 2:
                mobId = ConstMob.KHUNG_LONG + gender;
                break;
            case 4:
                mobId = ConstMob.KHUNG_LONG_ME + gender;
                break;
            case 7:
                if (task.index != 1) {
                    return false;
                }
                mobId = ConstMob.THAN_LAN_BAY + gender;
                break;
            default:
                return false;
        }
        for (Mob mob : zone.mobs) {
            if (mob.tempId == mobId && !mob.isDie()) {
                approachAndAttack(mob);
                return true;
            }
        }
        return step.mapId >= 0 && step.mapId != zone.map.mapId && travelTo(step.mapId);
    }

    private void approachAndAttack(Mob mob) {
        if (Util.getDistance(this, mob) > 90 && Math.abs(location.x - mob.location.x) > 25) {
            moveToward(mob.location.x);
        } else {
            if (Util.getDistance(this, mob) > 90 && !mob.isQuaiBay()) {
                location.y = mob.location.y;
                MapService.gI().sendPlayerMove(this);
                positionDisciple();
                MapService.gI().sendPlayerMove(pet);
            }
            attack(mob);
        }
    }

    private void attack(Mob mob) {
        synchronized (mob) {
            if (!mob.isDie()) {
                attackCount++;
                boolean ranged = mob.isQuaiBay() || attackCount % 4 == 0;
                boolean discipleFirst = attackCount % 2 == 0;
                long experience = discipleFirst ? attackDisciple(mob, ranged) : attackWith(this, mob, ranged);
                if (!mob.isDie()) {
                    long secondHit = discipleFirst ? attackWith(this, mob, ranged) : attackDisciple(mob, ranged);
                    experience += Math.min(secondHit, Long.MAX_VALUE - experience);
                }
                if (experience > 0) {
                    gainTraining(experience);
                    TaskService.gI().checkDoneTaskPower(this, nPoint.power);
                    if (!mob.isDie() && attackCount % 3 == 0) {
                        mob.retaliateAgainstBot(this);
                    }
                }
            }
        }
    }

    private long attackDisciple(Mob mob, boolean ranged) {
        if (pet.nPoint.mp < pet.nPoint.mpMax / 4 || pet.nPoint.stamina < 10) {
            pet.nPoint.setFullHpMp();
            pet.nPoint.stamina = pet.nPoint.maxStamina;
        }
        long experience = attackWith(pet, mob, ranged);
        if (experience > 0) {
            int previousLevel = Service.gI().getCurrLevel(pet);
            pet.nPoint.power += Math.min(experience, Math.max(0, pet.nPoint.getPowerLimit() - pet.nPoint.power));
            pet.nPoint.tiemNang += Math.min(experience, Long.MAX_VALUE - pet.nPoint.tiemNang);
            if (Service.gI().getCurrLevel(pet) > previousLevel) {
                updateDiscipleStats();
            }
        }
        return experience;
    }

    private long attackWith(Player attacker, Mob mob, boolean preferRanged) {
        if (!selectCombatSkill(attacker, preferRanged, Util.getDistance(attacker, mob))) {
            return 0;
        }
        double previousHp = mob.point.hp;
        SkillService.gI().useSkill(attacker, null, mob, null);
        double damage = previousHp - mob.point.hp;
        if (damage <= 0) {
            return 0;
        }
        long experience = Math.max(0, mob.getTiemNangForPlayer(attacker, damage));
        return Math.min(experience, Long.MAX_VALUE / MOB_EXPERIENCE_MULTIPLIER) * MOB_EXPERIENCE_MULTIPLIER;
    }

    public void gainTraining(long reward) {
        if (reward <= 0) {
            return;
        }
        int previousLevel = Service.gI().getCurrLevel(this);
        long previousPower = nPoint.power;
        long possiblePower = Math.max(0, nPoint.getPowerLimit() - nPoint.power);
        nPoint.power += Math.min(reward, possiblePower);
        nPoint.tiemNangUp(Math.min(reward, Long.MAX_VALUE - nPoint.tiemNang));
        int level = Service.gI().getCurrLevel(this);
        if (nPoint.power != previousPower) {
            equipAvailableGear();
        }
        if (level > previousLevel) {
            nPoint.hpg += 35 * (level - previousLevel);
            nPoint.mpg += 20 * (level - previousLevel);
            nPoint.dameg += 8 * (level - previousLevel);
            nPoint.calPoint();
            nPoint.hp = nPoint.hpMax;
            nPoint.mp = nPoint.mpMax;
            zone.load_Me_To_Another(this);
        }
    }

    private void patrol() {
        if (location.x == patrolX) {
            int center = zone == home ? patrolCenter : zone.map.mapWidth / 2;
            int offset = Math.min(70, Math.min(center, zone.map.mapWidth - 1 - center));
            patrolX = center + (patrolX <= center ? offset : -offset);
        }
        moveToward(patrolX);
    }

    private void moveToward(int x) {
        int nextX = location.x + Math.max(-55, Math.min(55, x - location.x));
        location.x = Math.max(0, Math.min(zone.map.mapWidth - 1, nextX));
        location.y = zone.map.yPhysicInTop(location.x, 0);
        MapService.gI().sendPlayerMove(this);
        positionDisciple();
        MapService.gI().sendPlayerMove(pet);
    }

    private boolean travelTo(int mapId) {
        WayPoint exit = findExit(mapId);
        if (exit == null) {
            return false;
        }
        int gateX = Math.max(0, Math.min(zone.map.mapWidth - 1, (exit.minX + exit.maxX) / 2));
        if (location.x != gateX) {
            moveToward(gateX);
            return true;
        }
        Map destinationMap = MapService.gI().getMapById(exit.goMap);
        Zone destination = trainingDestination != null && trainingDestination.map == destinationMap
                ? trainingDestination : zoneOn(destinationMap);
        enterZone(destination, exit.goX, exit.goY);
        return true;
    }

    private void enterZone(Zone destination, int x, int y) {
        synchronized (destination) {
            if (destination.questBotCount() >= 5) {
                trainingDestination = null;
                scheduleTrainingSearch(System.currentTimeMillis());
                return;
            }
            zone.removeQuestBot(this);
            removeFromView(this);
            removeFromView(pet);
            zone = destination;
            location.x = Math.max(0, Math.min(destination.map.mapWidth - 1, x));
            location.y = y;
            patrolX = location.x;
            localMobIndex = 0;
            destination.addQuestBot(this);
        }
    }

    private void removeFromView(Player character) {
        Message message = new Message(-6);
        try {
            message.writer().writeInt((int) character.id);
            Service.gI().sendMessAllPlayerInMap(zone, message);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } finally {
            message.cleanup();
        }
    }

    private Zone zoneOn(Map map) {
        return map.zones.get(Math.min(zone.zoneId, map.zones.size() - 1));
    }

    private WayPoint findExit(int targetMapId) {
        Queue<Map> pending = new ArrayDeque<>();
        Queue<WayPoint> firstExits = new ArrayDeque<>();
        Set<Integer> visited = new HashSet<>();
        visited.add(zone.map.mapId);
        for (WayPoint exit : zone.map.wayPoints) {
            Map neighbor = MapService.gI().getMapById(exit.goMap);
            if (!exit.isOffline && isPublicMap(neighbor) && visited.add(neighbor.mapId)) {
                pending.add(neighbor);
                firstExits.add(exit);
            }
        }
        while (!pending.isEmpty()) {
            Map current = pending.remove();
            WayPoint first = firstExits.remove();
            if (current.mapId == targetMapId) {
                return first;
            }
            for (WayPoint exit : current.wayPoints) {
                Map neighbor = MapService.gI().getMapById(exit.goMap);
                if (!exit.isOffline && isPublicMap(neighbor) && visited.add(neighbor.mapId)) {
                    pending.add(neighbor);
                    firstExits.add(first);
                }
            }
        }
        return null;
    }

    public static boolean isPublicMap(Map map) {
        return map != null && map.type == ConstMap.MAP_NORMAL && map.mapWidth > 0 && !map.zones.isEmpty();
    }
}
