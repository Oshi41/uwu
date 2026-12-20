# Wire networks

Use one saved network per name and server level. Call these APIs on the server
thread. Choose a stable lowercase name with letters, digits, underscores or
hyphens. The manager is shared by every dimension of the running server.

```java
WireNetwork network = WireNetwork.get(level, "items");
WireNetworkManager manager = WireNetworkManager.get(level.getServer());

var chunk = new ChunkSource(level, pos);
var block = new BlockSource(level, pos);
var item = new ItemStackSource(stack);
network.add(chunk);
network.add(block, storage);
network.add(item, storage);

var itemStorages = manager.items().get(item);
var networks = manager.from(storage);
var destinations = network.connections().get(storage);
```

## Explicit registration

- Register each member chunk with `add(chunk)`, including chunks containing
  only wire. Unloaded chunks become active when they reach FULL. Register
  one or more compatible handles with
  `add(source, firstStorage, secondStorage)`. Repeated entries are ignored.
- An item key identifies an item and a snapshot of its components, ignoring
  count. Register the same handle under a block or entity to give it a physical
  endpoint. One item key can have several handles at different locations.
- Use `remove(source, storage)` to detach one handle or `remove(source)` to
  detach all handles for that source. Other registrations stay intact.
- Call `update(entitySource)` when the entity moves. Block changes that affect
  wires or exposed corners trigger route updates through the server mixin.
- Chunk unload or `remove(chunk)` detaches the chunk's live blocks and entities.
  Item keys remain registered independently. Use `forgetChunk(chunk)` to delete
  the membership and saved endpoint positions permanently.

## Persistence and search

Each named network has a SavedData file `data/uwu_wire_<name>.dat` in its
dimension. The `Chunks` array records explicit memberships. The `Nodes` array
records endpoint block positions and implies membership in their chunks. Older
saves containing only `Nodes` still load. Wire-only chunks missing from those
saves need to be registered once.

Open each network with `WireNetwork.get(level, name)` after a server restart.
This restores the manager's membership index and activates already accessible
chunks without loading terrain. The chunk status hook activates other members
as they load. Use `network.positions(chunkPos)` to find saved locations and
explicitly register fresh storage handles. The network never scans inventories.
Removing a block source also forgets its saved position.

Use `network.savedChunks()` and `manager.savedIn(chunk)` for membership including
unloaded chunks. Use `network.chunks()` for active chunks.

The manager exposes read-only live views of `nodes()`, `entities()`, `items()`
and `connections()`. Use `from(source)` or `from(storage)` to find networks.
A chunk search includes explicit chunk registrations and active block sources
in that chunk. Shared entries remain visible until the last registration is
removed. Copy a view before iterating if the loop will mutate registrations.

Minecraft stores wire block states in the world. `WireNetwork.recalculate()`
calls `WireRoutes.connect()` to rebuild bidirectional reachability from those
states. The breadth-first search visits each reachable (position, face) pair
once and connects endpoints touching the same component. It does not retain
individual paths or allow transfers through unloaded chunks.
A storage touching separate runs cannot bridge them. Route discovery never
requests a chunk load or moves resources.
