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
- `common/src/main/java/o41i/uwu/api/network/iRoutes.java`
- `common/src/main/java/o41i/uwu/api/network/iNetworkManager.java`
- `common/src/main/java/o41i/uwu/api/network/NetworkKey.java`
- `common/src/main/java/o41i/uwu/network/Network.java`
- `common/src/main/java/o41i/uwu/network/NetworkManager.java`
- `common/src/main/java/o41i/uwu/network/NetworkRoutes.java`
- `common/src/main/java/o41i/uwu/network/WireRoutes.java`

### Wire and rendering

- `common/src/main/java/o41i/uwu/wire/WireBlock.java`
- `common/src/main/java/o41i/uwu/wire/WireEntity.java`
- `common/src/main/java/o41i/uwu/wire/WireShape.java`
- `common/src/main/java/o41i/uwu/wire/WireGeometry.java`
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

New keys append a per-level sequence to `uwu-wire-net-<chunkX>-<chunkZ>-<creationTick>` so components created in the same chunk and tick have distinct names. The manager saves the sequence with the networks. Older keys keep their original names unless duplicates need new identifiers.

`NetworkManager` owns the networks for one `ServerLevel`. The server-level mixin exposes it through `iNetworkManager.get(level)`.

The manager saves each nonempty network once, including its key and registered block, chunk, entity and item-stack sources. Only explicitly registered chunks appear in the node list. Loading rebuilds indirect chunk membership from blocks and resolved entities.

Storage handles exist only at runtime. Loading rediscovers handles for available sources. Unresolved entities retain their UUID and type until they can be registered again.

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

`iNetwork.onAdd(source, storage)` registers a source and a storage handle. Re-registering a moving entity refreshes its chunk index.

If no storage is supplied:

1. The registered resource implementations are checked in `WireResourcesRegistry`.
2. `ItemWireResource` asks the platform helper for an item storage.
3. The common item fallback searches vanilla containers, entities, and item stacks.
4. A source with no discovered storage is retained as an explicit node.

The network forbids storage handles for `ChunkSource`. Callers are responsible for choosing the correct level and thread.

`onRemoved(source, storage)` removes one handle. Passing null removes the source and all of its handles.

Iterate over the network to visit its registered sources. The iterator is read-only. Copy the sources before making changes during iteration. `storages(source)` returns a snapshot of the manually supplied and discovered handles for one source.

## 8. Manager indexes

`NetworkManager` creates a `ServerNetwork` for each persisted network. Its single-argument `afterAdd(source)` and `afterRemove(source)` hooks maintain membership indexes. The two-argument hooks report only real storage handles.

The server owns membership, storage registrations and route selection. Invalid chunk storage registrations and off-thread route or mutation requests log an error and leave the network unchanged. Off-thread route queries return an empty result without replacing the server's cached routes.

The `perSource` map holds every registered node, including wires and unloaded nodes with no handles. Each node remembers its chunk and which handles were supplied manually. A second index groups block and entity sources by chunk so loading or unloading a chunk visits only its members. Removing the last member releases the chunk index entry unless the network explicitly registered that chunk.

Queries are available through `iNetworkManager.fromSource(source)` and return snapshot streams, so callbacks can update the indexes during dispatch.

## 9. Block event lifecycle

The `ServerLevelMixin` intercepts `onBlockStateChange` and asks the level manager to route the change to `iNetwork.onBlockChanged` for each indexed network.

When a wire breaks, loses a face, or gains or loses a connection, `WireTopology` walks the affected loaded components. It also checks changes to the air gap at an outside corner. The walk starts from old members as well as changed positions so it finds both sides of a break. A block with disconnected opposite faces can belong to two networks.

The largest component by wire position count gets first choice of the old key. Each old network can survive in only one component. Additional fragments receive new keys. For a merge, the oldest network wins, followed by the one with the most registered nodes and then the packed creation chunk.

The survivor keeps its key and absorbs the other networks' nodes and live storage handles. The manager removes the absorbed networks from its indexes, so only the survivor is saved. Indirect chunk references do not count toward network size.

An explicitly registered inventory can seed its first run. A shared inventory can belong to multiple networks without joining them. Each network records the wire faces it owns and distinguishes discovered inventory nodes from explicit registrations. Losing the last contact removes a discovered inventory from that network.

When an inventory block is created, the manager looks for an adjacent wire network and registers the inventory source.

When a block is removed, the network removes every source registered at that block position.

`WireBlock` forwards neighbor changes to `onNeighbourChanged` for each network at the wire. Refreshing a neighboring inventory replaces discovered handles and preserves separately registered handles.

## 10. Chunk lifecycle

`ChunkMapMixin` reports chunk status to the manager. Below FULL, the manager closes the chunk to routing, releases its storage handles, and separates loaded components that depended on it. Dormant sources stay indexed. At FULL or higher, it checks stored members, wire block entities and indexed wires along neighboring borders, then reconnects reachable components and discovers available inventories. Callers must supply custom handles again after unloading.

## 11. Reachability algorithm

Call `network.routes()` on the server thread to obtain an `iRoutes` snapshot. Each directed route has a source and storage at each end. Use `routes.network()` for the network key and `route.resource()` for the shared resource ID.

```java
var routes = network.routes();
var outgoing = routes.from(source).toList();
var firstDestination = routes.from(storage).map(route -> route.to()).findFirst();
var items = routes.forResource(itemResourceId).toList();
```

`routes.all()` streams the entire network. Selection follows Minecraft block position order (Y, Z, X), then resource ID, block before entity, entity UUID and handle registration order for ties. Destinations follow the same order. Only loaded block sources and live entities in this level have a physical position. Standalone item stacks and chunk registrations have no route.

The network reuses its snapshot until membership, registered handles, wire connectivity, relevant block states or chunk availability change. Lookups also check tracked entities for movement, removal or dimension changes. Call `network.invalidateRoutes()` to discard the snapshot after an external change or `network.recalculateRoutes()` to rebuild immediately from registered handles. Adapters replacing a handle must update its registration. An existing snapshot keeps its original endpoints, so query the network again after changes. Route indexes stay in memory and are never saved.

`NetworkManager` uses `getChunkNow` for topology reads. Unavailable cells are closed to both straight connections and outside bends. A single-face extension with one owner and no possible bend obstruction uses only immediate neighbors.

`WireGeometry` supplies shared edge and contact rules for rendering, topology and routing. `WireRoutes` walks connected faces. `NetworkRoutes` uses only the faces owned by the current network and indexes each reachable group of terminals by resource.

For each endpoint position:

1. Scan the endpoint block and adjacent block positions.
2. Start from every matching wire face.
3. Perform a breadth-first walk across wire faces.
4. Group contacted storage handles by resource ID and share each ordered group across its members.
5. Stream directed pairs on demand, skipping self-pairs and duplicate contacts. A component with N terminals needs linear group storage even when it exposes N × (N − 1) pairs.

A `Track` is a pair of `BlockPos` and `Direction`, so opposite faces in the same block remain distinct.

The search follows three kinds of movement:

- **Inside corner**: turn onto a perpendicular face in the same block.
- **Straight continuation**: move to the adjacent block and continue on the same face.
- **Outside convex bend**: cross open space and wrap onto a diagonal face if the support and obstruction rules agree.

Terminals do not bridge separate wire components. If two wire runs meet only at a terminal storage, the storage appears on both components but the components do not merge.

This is a reachability check. It does not provide shortest paths, bottlenecks, transfer capacity, or resource amounts.

## 12. Storage operations

`iUniStorage<T>` provides:

- `resource()` to identify the `iWireResource<T>` category;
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

- Clicking a wire selects only the component attached to that face. The client traversal stops at `wire-probe-range`
  from the player, and terminal shapes beyond that range are not highlighted. Opposite faces highlight separately until
  a connection joins them.
- A new probe click replaces the previous selection. Leaving the probe in hand also clears the highlight.
- Client previews can stop at the edge of loaded terrain. They never write to the server's indexes or decide whether a transfer can run.
- Right-clicking a wire resolves its current network from `iNetworkManager`. The server reports the persistent key and
  active storage-node count using `network.activeSize()`.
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

## 15. Current tests

Unit tests cover network source indexes, storage removal, persistence, and wire graph concepts.

Focused unit tests exercise the current `Network` and `NetworkManager` implementation in `NetworkIndexTest`.
Shared server GameTests cover bridge removal and repair, shared inventories, partial face loss, obstructed bends and block/entity lifecycle behavior across loaders. The chunk test runs both manager callbacks on a U-shaped wire spanning two chunks while the test server keeps the terrain loaded.
