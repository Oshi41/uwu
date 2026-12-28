# ROADMAP

This roadmap documents the current implementation and the next implementation stages. It describes intended work, not behavior that has already shipped unless explicitly marked under "Current implementation".

## Current implementation

### Mod and loaders

- Minecraft `1.21`
- Java `21`
- Fabric `0.100.1+1.21`
- Forge `51.0.17`
- NeoForge `21.0.37-beta`
- Shared common module with loader-specific entry points
- ServiceLoader platform abstraction
- Custom dynamic wire resource registry

### Wire block

- `item_wire` is registered as an item and a multiface wire block.
- A block state can hold a wire face on any of the six directions.
- Placement targets the clicked support face.
- Wire shapes support straight runs, inside corners, outside convex bends, and wrapped surfaces.
- The block entity caches visible wire parts once per tick.
- A custom block entity renderer draws the wire body and narrow stripe texture.

### Network core

- Server-level network manager stored with Minecraft `SavedData`.
- Per-dimension network ownership through exact block and chunk positions.
- Stable network key based on creation chunk and server game time.
- Block, chunk, entity, and item-stack source types.
- Manager indexes for source-to-network lookup.
- Block-state change and chunk-status mixins.
- Persistence of network keys and block/chunk membership.
- Runtime storage handle discovery and rediscovery.
- Per-network route snapshots with deterministic selection by source, resource category and storage handle.

### Resources

- Generic `iUniStorage<T>` and `iUniStack<T>` interfaces.
- One source can expose multiple `iUniStorage` instances, identified by resource category.
- Generic resource registration through `iWireResource<T>`.
- Item resource implementation.
- Simulated and real item extraction/insertion.
- Vanilla Container fallback.
- Fabric, Forge, and NeoForge item capability adapters.

### Explicitly not implemented

- Automatic transfer scheduling.
- Rule selection or rule execution.
- Transfer windows or routing capacity.
- Shortest-path or weighted routing.
- Filtering, priorities, redstone, channels, or UI configuration.
- Fluid, energy, gas, or other concrete resource adapters beyond the item API.

## Phase 1: Stabilize the network

**Goal:** make the current network reliable before building transfer execution.

1. [x] Reconcile the old test names with the current `Network` implementation.
2. [x] Add direct tests for `NetworkManager.onBlockCreated`, `onBlockChanged`, and `onBlockRemoved`.
3. [x] Add shared server lifecycle tests for wire placement and storage discovery across all loader adapters.
4. [x] Verify persistence and reload behavior for block and chunk sources in unit coverage.
5. [x] Verify that live storage handles are rebuilt when saved block sources are loaded.
6. [x] Verify entity movement refreshes indexes and chunk membership.
7. [x] Add a server-thread ownership guard to network mutation APIs.
8. [x] Audit collection mutability: public lookup views are copied before mutation.
9. [x] Document and test unsupported source combinations.

## Phase 2: Complete wire routing

**Goal:** turn reachability into a stable routing primitive.

1. [x] Introduce a dedicated route recalculation API.
2. [x] Index routes by network, source, resource, and storage.
3. [x] Define route invalidation on block, wire, entity, chunk, and storage changes.
4. [x] Add loaded-chunk checks during route calculation.
5. [x] Add route tests for:
   - straight runs;
   - inside corners;
   - outside bends;
   - terminal-only connections;
   - opposite faces;
   - missing chunks;
   - unloaded chunks;
   - split wire components;
   - multiple storage terminals.
6. [x] Separate geometry connectivity from network reachability to reduce duplicate rules.
7. [x] Add deterministic route ordering for transfer selection.
8. [x] Cache route results only where invalidation is complete and observable.

See [route queries and invalidation](NETWORK.md#11-reachability-algorithm) for the API and cache lifetime.

## Phase 3: Add transfer scheduling

**Goal:** execute resource transfers safely and predictably.

1. Add a server network tick or scheduled task.
2. Add a transfer plan containing source, resource, destination, amount, and route.
3. Reserve capacity before committing the plan.
4. Run source and destination simulations before extraction and insertion.
5. Commit only the accepted amount.
6. Support partial transfers.
7. Implement retries and failure accounting.
8. Prevent the same source/destination pair from being processed twice per tick.
9. Make tick delays and transfer rates configurable by rule.

The item implementation already exposes the needed `simulate` and real insert/extract operations, so it can serve as the first end-to-end transfer implementation.

## Phase 4: Implement network rules

**Goal:** allow players or machines to control network behavior.

1. Add rule storage to a network or an attached block.
2. Implement source selection.
3. Implement resource selection.
4. Implement destination selection.
5. Implement transfer rate selection.
6. Add import/export modes.
7. Add resource filters.
8. Add priority ordering.
9. Add round-robin, least-full, most-full, and first-fit strategies.
10. Add redstone or signal conditions.
11. Persist rules and validate them after restore.

## Phase 5: Expand resource types

**Goal:** make the generic network usable with more than items.

1. Define a fluid resource adapter and stack model.
2. Define an energy resource adapter and amount model.
3. Add platform adapters for fluid and energy APIs.
4. Reuse routing and scheduling independently of resource implementation.
5. Add resource compatibility checks for sources and destinations.
6. Add no-mixing and resource-class rules.

## Phase 6: Improve user experience

**Goal:** make routes and rules visible and configurable in-game.

1. Add network diagnostics for loaded and missing endpoints.
2. Add route and wire-state debug output.
3. Add an in-game rule editor.
4. Add wire visual states for active routes and blocked transfers.
5. Add hover text and block tooltips.
6. Add localization beyond `en_us`.
7. Add recipes and progression data.
8. Add data-driven resource and compatibility registration.

## Cross-loader validation

Before release, each loader should pass:

- unit tests in the common module;
- game tests for wire placement and removal;
- item storage discovery;
- item extraction and insertion;
- network persistence and reload;
- chunk load and unload behavior;
- item stack and container interoperability.

The loader matrix is:

| Loader | Registry/entry point | Storage adapter |
|---|---|---|
| Fabric | `FabricModInitializer` | Fabric Transfer API |
| Forge | `@Mod` entry point | Forge item capability |
| NeoForge | `@Mod` entry point | NeoForge item capability |
