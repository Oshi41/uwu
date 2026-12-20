# How wire networks work

The [registration guide](NETWORK.md) covers the public API. This walkthrough
follows one connection through a chunk unload, a server restart and a reload.

## A wire crosses three chunks

Suppose a sender at x = 14 and a receiver at x = 32 share the same height
and z coordinate. A continuous row of floor wires occupies x = 15 through 31.
Register all three chunks and supply the two storage handles.

```text
Chunk A (x = 0..15)    Chunk B (x = 16..31)    Chunk C (x = 32..47)
          sender --[15]---[16]--- ... ---[31]--- receiver
```

Chunk B contains no storage. Its explicit registration is the only record
that this network uses it. Assuming there is no alternate route, the sender
sees the following changes.

| Event | B is saved | B is active | Sender reaches receiver |
|---|---|---|---|
| All three chunks and both handles are active | Yes | Yes | Yes |
| B unloads | Yes | No | No |
| B returns with the wires intact | Yes | Yes | Yes |
| A wire in B breaks | Yes | Yes | No |
| The caller permanently forgets B | No | No | No |

When B unloads, [ChunkMapMixin](src/main/java/o41i/uwu/mixin/ChunkMapMixin.java)
reports the status change to the manager. The manager looks up networks in
`savedIn(B)` and calls `remove(B)` on each one. The active route disappears.
The saved entry remains, so the same lookup finds those networks when B
reaches Minecraft's `FULL` status again.

If A unloads instead, the network also releases the sender's live handle.
After A returns, its position is available through `positions`. The caller
must register a fresh handle before the sender can participate again.

## What survives a restart?

[WireNetwork](src/main/java/o41i/uwu/network/WireNetwork.java) extends
Minecraft's `SavedData`. The level stores each named network in
`data/uwu_wire_<name>.dat` under that dimension's save directory.

| Data | Owner | How it returns |
|---|---|---|
| Explicit chunk registrations | Network NBT array `Chunks` | Decode each packed `ChunkPos`. |
| Block endpoint positions | Network NBT array `Nodes` | Decode each packed `BlockPos` and group it by chunk. |
| Wire faces and surrounding blocks | Minecraft world chunks | Read current block states during routing. |
| Face-to-network ownership | Wire block entity NBT list `Networks` | Resolve each face's saved network name when its block entity joins the level. |
| Block, entity and item handles | Caller | Register live handles again with `add`. |
| Active chunks and reachable pairs | Runtime network | Check chunk availability and recalculate as handles return. |

`WireNetwork.get(level, name)` opens the file on first access. The manager
knows about a saved network only after it has been opened. Loading the file
indexes the union of explicit chunks and chunks inferred from `Nodes`.
`getChunkNow` checks which chunks are already available without requesting
terrain. Later chunk events activate the remaining members.

When a wire block entity loads, it resolves the saved network for each face.
An unassigned face joins a touching wire network, or creates one named from
its chunk, creation game time, position and face. Joining two network
components retains the larger network, preferring the older one on a tie.

Keeping the two arrays separate matters when the last endpoint disappears.
An inferred chunk loses membership when its last saved position is removed.
An explicitly registered chunk can still carry wires, so it remains a member
until `forgetChunk` removes it. Older files containing only `Nodes` recover
their endpoint chunks. Register any missing wire-only chunks once with `add`.

## How the search follows wires

`WireNetwork.recalculate()` groups live block and entity handles by position.
It creates a fresh [WireRoutes](src/main/java/o41i/uwu/network/WireRoutes.java)
for each rebuild. The search answers which peers are reachable. It does
not store a shortest path, assign capacity or move resources.

1. **Find starting faces.** `connect` checks each endpoint's block and its
   six neighbors. A wire run far from every endpoint cannot contribute a pair.
2. **Walk one connected component.** `start` uses a FIFO queue. A visited
   entry contains both position and face, so floor and ceiling tracks in the
   same block stay separate unless a connecting face or another path joins them.
3. **Follow each edge.** `follow` first checks for an inside corner on the
   same block, then a straight continuation on the neighboring block. An
   outside bend can wrap onto the diagonal face only across an air gap.
   Unavailable terrain counts as closed, preventing a bend through an
   unloaded chunk.
4. **Publish peers.** Each component contributes both directions for every
   pair of distinct handles touching it. A storage touching two separate runs
   is a terminal on both. The search never jumps between runs through it.

For example, if one wire run joins A to B and a separate run joins B to C,
B sees both peers. A sees only B unless a wire path also joins the runs.
For a component with `n` distinct handles, the search emits up to
`n × (n - 1)` directed entries. The visited set avoids walking the same
wire face again during that rebuild.

## How the shared index stays consistent

[WireNetworkManager](src/main/java/o41i/uwu/network/WireNetworkManager.java)
belongs to the Minecraft server and covers all dimensions. It maintains
read-only views of registrations and connections across opened networks.
Block and chunk keys include the dimension.

When two networks both report the same pair, the manager counts two
contributions and exposes one entry. If one network loses its route, the
other contribution keeps the entry visible. Each rebuild compares the old
and new pairs and sends only additions and removals to the manager.

[ServerLevelMixin](src/main/java/o41i/uwu/mixin/ServerLevelMixin.java)
reports wire changes and changes between air and non-air blocks. The latter
can block or expose an outside corner. Callers report entity movement with
`update(entitySource)` so the next search uses the new block position.

The [unit tests](src/test/java/o41i/uwu/network/WireNetworkTest.java) cover
the three-chunk example, compressed save files, bends and shared entries.
The [server GameTest](src/main/java/o41i/uwu/tests/NetworkChecks.java) checks
placement, removal and handle registration against a Minecraft world.
