# Wire networks

Use a wire network to find which storage handles can reach each other through
placed wires. The caller supplies the handles and performs any resource transfer.
For the search algorithm, save format and a three-chunk example, see
[How wire networks work](NETWORK_INTERNALS.md).

## Register a storage

Use one saved network per name and server level. Call these APIs on the server
thread. Choose a stable lowercase name with letters, digits, underscores or
hyphens. The manager is shared by every dimension of the running server.

In this example, `level` is a `ServerLevel`, `pos` is a `BlockPos`, `stack` is an
`ItemStack` and `storage` is the handle the caller wants to expose.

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

The two calls that register `storage` give it a physical endpoint and an item
key. Removing the item key leaves the block endpoint connected. A second
storage becomes reachable once it touches the same connected run of wire.

## Which lookup should I use?

| Question | Query |
|---|---|
| Which peers can this storage reach in this network? | `network.connections().get(storage)` |
| Which peers can it reach across all opened networks? | `manager.connections().get(storage)` |
| Which networks registered this handle? | `manager.from(storage)` |
| Which handles are registered at this block? | `manager.nodes().get(block)` |
| Which networks have this chunk active or have live blocks in it? | `manager.from(chunk)` |
| Which networks remember this chunk, even when unloaded? | `manager.savedIn(chunk)` |
| Which chunks can participate in this network's routing? | `network.chunks()` |
| Which chunks belong to this network, including unloaded ones? | `network.savedChunks()` |
| Which saved endpoint positions should I revisit after load? | `network.positions(chunkPos)` |

Here `chunk` is a `ChunkSource` that includes the level. `chunkPos` is the
Minecraft `ChunkPos` within the network's dimension. Query views reflect
later changes. Copy them with `Set.copyOf(...)` before removing registrations
in a loop. The set returned by `positions` is already a snapshot.

## Change registrations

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

## Restore a network

Open each network with `WireNetwork.get(level, name)` after a server restart.
This restores the manager's membership index and activates already accessible
chunks without loading terrain. The chunk status hook activates other members
as they load. Use `network.positions(chunkPos)` to find saved locations and
explicitly register fresh storage handles. The network never scans inventories.
Removing a block source also forgets its saved position.

If a destination is missing, check both endpoints in `network.nodes()` or
`network.entities()`. Then check every intervening chunk in `network.chunks()`.
A saved position can exist without a live handle, and an unloaded wire-only
chunk can interrupt a route even when both endpoint chunks are active.
