package com.girlkun.models.map.doanhtrai;

import com.girlkun.models.map.Zone;
import com.girlkun.models.player.Player;
import com.girlkun.services.Service;
import com.girlkun.services.func.ChangeMapService;
import java.util.ArrayList;
import java.util.List;

public class DoanhTraiService {

    private static final DoanhTraiService INSTANCE = new DoanhTraiService();
    private final List<DoanhTrai> doanhTrais = new ArrayList<>();

    public static DoanhTraiService gI() {
        return INSTANCE;
    }

    private DoanhTraiService() {
        for (int i = 0; i < DoanhTrai.AVAILABLE; i++) {
            doanhTrais.add(new DoanhTrai(i));
        }
    }

    public void addMapDoanhTrai(int id, Zone zone) {
        doanhTrais.get(id).addZone(zone);
    }

    public Zone getPublicZone(int mapId) {
        return doanhTrais.get(0).getMapById(mapId);
    }

    public synchronized void joinDoanhTrai(Player player) {
        DoanhTrai camp = doanhTrais.get(0);
        Zone entrance = camp.getMapById(53);
        if (entrance == null) {
            Service.gI().sendThongBao(player, "Doanh trại chưa sẵn sàng");
            return;
        }
        camp.preparePublicRun(player);
        ChangeMapService.gI().changeMapInYard(player, 53, -1, 60);
    }
}