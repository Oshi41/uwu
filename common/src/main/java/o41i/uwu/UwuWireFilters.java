package o41i.uwu;

import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.api.wire.upgrades.iWireFilter;
import o41i.uwu.registry.DataStorage;

public class UwuWireFilters extends DataStorage<iWireFilter<?>> {
    UwuWireFilters() {
        super(iRegistry.create(UwuModCommon.rc("wire_filters")));
    }
}
