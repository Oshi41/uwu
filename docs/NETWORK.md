# Network Implementation

This document describes how the current network implementation works. It is intentionally implementation-focused and distinguishes existing behavior from the planned transfer-rule system.

## 1. Design summary

The network has three separate concepts:

- **Wire geometry**: the block state and faces that form a route.
- **Network membership**: server-side registrations of sources, chunks, blocks, entities, and item-stack keys.
- **Resource storage**: platform adapters that make a source behave like `iUniStorage<T>`.

Wires connect storages geographically. The current code does not decide or execute resource transfers.

## 2. Repository layout

### Common network API

- `common/src/main/java/o41i/uwu/api/network/iNetwork.java`
- `common/src/main/java/o41i/uwu/api/network/iNetworkManager.java`
- `common/src/main/java/o41i/uwu/api/network/NetworkKey.java`
- `common/src/main/java/o41i/uwu/network/Network.java`
- `common/src/main/java/o41i/uwu/network/NetworkManager.java`
- `common/src/main/java/o41i/uwu/network/WireRoutes.java`

### Wire and rendering

- `common/src/main/java/o41i/uwu/wire/WireBlock.java`
- `common/src/main/java/o41i/uwu/wire/WireEntity.java`
- `common/src/main/java/o41i/uwu/wire/WireShape.java`
- `common/src/main/java/o41i/uwu/client/WireRenderer.java`

### Resources and transfers

- `common/src/main/java/o41i/uwu/api/iUniStorage.java`
- `common/src/main/java/o41i/uwu/api/iUniStack.java`
- `common/src/main/java/o41i/uwu/api/transfer/iWireResource.java`
- `common/src/main/java/o41i/uwu/api/transfer/iTransferRule.java`
- `common/src/main/java/o41i/uwu/transfer/ItemWireResource.java`
- `common/src/main/java/o41i/uwu/transfer/ItemStackStorage.java`

## 3. Wire block

`WireBlock` is a `MultifaceBlock`. Its state can contain a wire face on each side of a block. Placement is restricted to the clicked support face, and the block is configured as no-collision, no-occlusion, instabreak, and push-destroy.

Removing a partial face can drop the removed item stack. Removing or replacing the full block follows normal block removal and the loot table.

`WireEntity` creates a lightweight cached view of the visible wire parts. It samples each shape at most once per game tick and invalidates the cache when block state changes.

## 4. Wire geometry

`WireShape` builds the client-visible and collision geometry for a wire face. For each face, it examines the two tangential directions and produces:

- a central body strip;
- a narrow inner stripe;
- straight extensions;
- inside corners;
- outside/convex bends.

Rendering uses the block entity's visible wire parts and bakes UV-mapped meshes. The wire texture is split across body and side/bend regions.

The geometry lookup refuses to load chunks on outline queries from `ServerLevel`. Missing or unavailable chunks are treated as closed for that query.

## 5. Network keys and persistence

`NetworkKey` contains:

- a dimensionless `ChunkPos` creation position;
- the server game time used during creation;
- a generated name.

The name format is `uwu-wire-net-<chunkX>-<chunkZ>-<creationTick>`. Network keys are persisted in the dimension's `SavedData`.

`NetworkManager` owns networks for one `ServerLevel` and stores them by `NetworkKey`. It is attached to `ServerLevel` through the server-level mixin and is exposed through `iNetworkManager.get(level)`.

`NetworkManager` persists:

- the network key;
- block and chunk sources;
- whether a block or chunk source is explicit;
- network membership.

Storage handles are runtime objects and are not persisted. On restart or chunk reload, callers or platform adapters must rediscover storage handles.

## 6. Source types

An `iSource<T>` identifies a network node and can hold a live resolved object.

| Source | Current identity | Storage discovery |
|---|---|---|
| `BlockSource` | Exact dimension and `BlockPos` | Block entity, container, or platform capability |
| `ChunkSource` | Exact dimension and `ChunkPos` | Chunk membership only; no storage handle |
| `EntitySource<T>` | Entity UUID and entity type | Entity item capability/container |
| `ItemStackSource` | Item and components, ignoring count | Optional item capability or mutable item stack |

Exact block and chunk positions include the dimension. Entity sources resolve across server levels and rebuild lazily through their UUID. Item-stack sources use item identity plus data components.

## 7. Network registration

`Network.add(source, storage)` registers a source and a storage handle.

If no storage is supplied:

1. The registered resource implementations are checked in `WireResourcesRegistry`.
2. `ItemWireResource` asks the platform helper for an item storage.
3. The common item fallback searches vanilla containers, entities, and item stacks.
4. A source with no discovered storage is retained as an explicit node.

The network forbids storage handles for `ChunkSource`. It also prevents a source from being registered in a network owned by another level.

`Network.remove(source, storage)` removes one storage handle. `Network.remove(source)` removes all storage handles and can remove the source itself when no explicit or storage registration remains.

Dirty sources are copied into `dirty()` when their membership or storage set changes. Saving clears the dirty set and marks the saved data clean.

## 8. Manager indexes

`NetworkManager` maintains four independent indexes:

- block source to networks;
- chunk source to networks;
- entity source to networks;
- item-stack source to networks.

Block and entity registrations also contribute a chunk reference. `chunkReferences` counts references so chunk membership is retained until the final network leaves or removes that chunk.

Queries are available through `iNetworkManager.fromSource(source)` and return live stream views. Server code must copy collections before mutating indexes in a loop.

## 9. Block event lifecycle

The `ServerLevelMixin` intercepts `onBlockStateChange` and calls `NetworkManager.onBlockChanged`.

When a wire block is created:

1. Existing membership for the block position is checked.
2. An adjacent network is selected if one is connected.
3. A new network is created when no adjacent network exists.
4. Inventory storage is discovered on wire faces.

When an inventory block is created, the manager looks for an adjacent wire network and registers the inventory source.

When a block is removed, the network removes every source registered at that block position.

Neighbor updates are currently not used to mutate membership. Reachability is derived from the live wire block state as needed.

## 10. Chunk lifecycle

The `ChunkMapMixin` reports FULL chunk state changes to the manager. Loading and unloading callbacks are implemented but do not currently alter persisted registrations.

Membership remains available in `SavedData`; block and chunk indexes are rebuilt through the current level and persisted source data.

The WireRoutes implementation has no explicit chunk-availability loading mechanism. It only receives block-state lookups and treats an unavailable or closed block as non-air.

## 11. Reachability algorithm

The network API is not currently route-aware. `Network.getConnections(from)` returns every storage registered in the network except `from`.

`WireRoutes` is a separate routing primitive. It is implemented but is not called by the current `Network` or `NetworkManager` implementation.

`WireRoutes` performs a breadth-first search for a connected component of wire faces.

For each endpoint position:

1. Scan the endpoint block and adjacent block positions.
2. Start from every matching wire face.
3. Perform a breadth-first walk across wire faces.
4. Record storage handles attached to touched endpoint positions.
5. Publish every directed pair within the component except self-pairs.

A `Track` is a pair of `BlockPos` and `Direction`, so opposite faces in the same block remain distinct.

The search follows three kinds of movement:

- **Inside corner**: turn onto a perpendicular face in the same block.
- **Straight continuation**: move to the adjacent block and continue on the same face.
- **Outside convex bend**: cross open space and wrap onto a diagonal face if the support and obstruction rules agree.

Terminals do not bridge separate wire components. If two wire runs meet only at a terminal storage, the storage appears on both components but the components do not merge.

This is a reachability check. It does not provide shortest paths, bottlenecks, transfer capacity, or resource amounts.

## 12. Storage operations

`iUniStorage<T>` provides:

- `resourceId()` to identify the resource category;
- `stacks()` to inspect available resources;
- `extract(requests, simulate)` to remove resources;
- `insert(requests, simulate)` to add resources.

The item implementation:

- compares item and component identity;
- respects container placement rules;
- respects stack limits;
- supports insertion and extraction over multiple slots;
- returns only the stacks actually transferred;
- can execute or simulate operations.

Platform adapters:

- Fabric uses `ItemStorage.SIDED` and wraps the Fabric Transfer API storage.
- Forge uses `ForgeCapabilities.ITEM_HANDLER`.
- NeoForge uses `Capabilities.ItemHandler.BLOCK`, `ENTITY`, and `ITEM`.
- The common fallback uses vanilla `Container` and `ItemEntity` APIs.

## 13. Wire Probe

The `wire_probe` item exposes network state in the game.

- While held, nearby wire block entities render with a translucent probe effect that fades with distance.
- Right-clicking a network block or an adjacent network node resolves the current network from `iNetworkManager`.
- The action reports the network key and the number of registered nodes in the action-bar chat message.
- The item is registered in the shared creative tab and uses the existing `wire_probe.png` texture.

## 14. Planned transfer rules

`iTransferRule<T>` defines the future four-step pipeline:

1. `from(level, network)` selects source storages.
2. `what(from)` selects stacks to extract.
3. `where(level, network)` selects destination storages.
4. `howFast(destination, stacks)` defines transfer rate.

`iTransferRate` exposes an amount and default tick delay. No implementation of a transfer scheduler or rule executor exists in the current source tree.

The future executor should:

- use simulation for the destination and source where possible;
- apply the transfer window once per tick or configured delay;
- preserve stack identity and component data;
- handle partial moves and transfer failures;
- make rules resource-specific;
- prevent a rule from creating feedback loops or duplicate transfers.

## 14. Current tests

Unit tests cover network source indexes, storage removal, persistence, and wire graph concepts.

Focused unit tests exercise the current `Network` and `NetworkManager` implementation in `NetworkIndexTest`.
Shared server GameTests exercise network sources and block/entity lifecycle behavior across loaders.
