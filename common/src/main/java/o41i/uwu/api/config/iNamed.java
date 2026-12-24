package o41i.uwu.api.config;

import net.minecraft.network.chat.Component;

public interface iNamed extends iSaved {
    ConfigKey key();

    Component description();
}
