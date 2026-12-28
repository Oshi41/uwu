# uwu

**uwu** is a Minecraft 1.21 multiloader mod that creates one logical network from wires and the resources attached to them.

The aim is to place wires on surfaces and let chests, machines, entities, and other compatible storage sources become nodes in the same network. Wires connect those nodes physically, while a future rule system will decide what moves, where it moves, and how quickly it moves.

## Current state

- A surface-mounted `item_wire` block is implemented and supports multiple directions on a single block.
- The common network API registers block, chunk, entity, and item-stack sources.
- Server-side networks are indexed and persisted per Minecraft level.
- [Wire routes](NETWORK.md#11-reachability-algorithm) expose reachable storage pairs by network, source, resource and storage handle.
- Item storage is adapted across Fabric, Forge, and NeoForge.
- The Wire Probe highlights the selected network only within its configured range and reports its network ID and active
  node count.
- No automated transfer rule or in-world transfer engine is active yet.

## Resource model

A resource is represented by an `iWireResource<T>`. It defines the resource ID, highlight color, and storage factory for
a source. The storage interface exposes current stacks and supports simulated or real insert and extract operations.

The first implementation is item transfer:

- `ItemWireResource` identifies item resources and uses the predefined dark green highlight color.
- `ItemStackUniStack` represents an item resource and count.
- `ItemStackStorage` supplies insertion and extraction for vanilla containers and item stacks.
- Fabric, Forge, and NeoForge adapters connect platform item-handler APIs to the common interface.

## Future direction

The planned transfer rules will operate on networks rather than on individual cables:

1. Select source storages.
2. Select resource stacks to take.
3. Select destination storages.
4. Apply a transfer rate.
5. Use simulation before committing a transfer.

Those rules will allow the network to support filtering, routing priorities, imports, exports, balancing, and other resource-specific behavior.

## Platform support

The project uses a shared common module with loader-specific entry points:

| Loader | Module |
|---|---|
| Fabric | `fabric` |
| Forge | `forge` |
| NeoForge | `neoforge` |

The mod targets Minecraft `1.21`.
