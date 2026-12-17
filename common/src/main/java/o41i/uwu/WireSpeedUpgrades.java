package o41i.uwu;

import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.api.wire.upgrades.iSpeedUpgrade;
import o41i.uwu.registry.DataStorage;

public class WireSpeedUpgrades extends DataStorage<iSpeedUpgrade> {
    WireSpeedUpgrades() {
        super(iRegistry.create(UwuModCommon.rc("wire_speed_upgrade")));
    }
}
