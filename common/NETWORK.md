# Conduit networks

Create one network for each compatible conduit type in each server level.
Keep the network and rule instances for the lifetime of the level.

```java
ConduitNetwork<ItemStack> items = new ConduitNetwork<>(level, itemAdapter);
var destinations = items.connections(sender).toList();
var result = items.process(rule);
```

Construction subscribes to block changes and chunk accessibility events and indexes
already accessible chunks. Call `onNodeChanged(pos)` when a capability changes
without a block-state update. Run all calls on the server thread.

## Adapter responsibilities

- Enumerate compatible wire positions in the supplied chunk on load. Prefer a
  position index or wire block entities over scanning every block.
- Return a positive per-tick capacity for wires. All six faces connect.
- Resolve adjacent inventories from the supplied chunk only. Use one stable
  handle per inventory position. Inventories terminate paths.
- Move the requested variant directly, respecting the supplied limit and current
  inventory contents. Return only the amount committed. A failed insertion must
  leave the sender whole. Simulating both operations alone cannot guarantee this.

## Routing and timing

Each source search maximizes the minimum wire capacity along a path. Cached
search trees are invalidated by wire changes. A route is checked against loaded
chunks and current usage before each move. Saturated paths can be bypassed.
One source/stack/destination attempt uses one path. Parallel paths are not summed.

For example, wires rated 64, 16 and 32 allow 16 units per tick. If another
transfer already used 10 on the middle wire, 6 remain on that path. The rule
also limits the total per destination over its tick delay (default 24 ticks).
Only committed amounts consume either allowance. Call process when a transfer
is needed. No background task moves resources along wires.
