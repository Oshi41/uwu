package o41i.uwu.config;

import net.minecraft.network.chat.Component;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.config.ConfigField;
import o41i.uwu.api.config.ModConfig;
import o41i.uwu.api.config.iValidator;

public final class UwuConfig extends ModConfig {
    public final ConfigField<Long> wireProbRange;

    public UwuConfig() {
        super(UwuModCommon.MOD_ID);

        var clientSection = this.section("client", Component.translatableWithFallback("config.uwu.client.section", "Client settings"));
        this.wireProbRange = clientSection.field("wire-probe-range", 32, Component.translatableWithFallback("config.uwu.client.wire-probe-range", "Wire Probe range"))
                .validateWith(iValidator.range(1L, 128L));
    }
}
