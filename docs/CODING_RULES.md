# Coding Rules

These rules apply to all code added or changed in this repository.

When a rule conflicts with an existing implementation, do not silently preserve the old behavior. Update the smallest affected area and add or adjust the focused tests that prove the new behavior.

## 1. Readability comes first

The repository is public infrastructure for a mod and may be consumed or adapted by other modders. Clear code is more important than clever code.

- Prefer explicit names over abbreviations.
- Prefer a small, understandable method to a compact implementation.
- Put the reason for a non-obvious decision in a short comment.
- Do not add comments that restate the code.
- Keep methods focused on one responsibility.
- Keep public APIs smaller than implementation classes.
- Make invalid states and unsupported inputs fail immediately.
- Prefer compile-time types and checked domain objects over loose strings or `Object` casts.
- Use existing package boundaries as the authority:
  - `api` describes public contracts;
  - `network` owns graph and manager behavior;
  - `wire` owns wire blocks and geometry;
  - `transfer` owns resource adapters;
  - `platform` and `services` own loader differences.
- Do not expose mutable internals unless mutation is the contract.
- Return snapshots with `Set.copyOf(...)`, `List.copyOf(...)`, or `Map.copyOf(...)` when callers might mutate collections in the same operation.

## 2. Interfaces hide implementation complexity

Use interfaces for boundaries that are intended to be implemented or replaced.

Existing examples include:

- `iNetwork`
- `iNetworkManager`
- `iUniStorage`
- `iUniStack`
- `iWireResource`
- `iTransferRule`
- `iSource`
- `iPlatform`

Required interface rules:

- A public interface must describe behavior, not expose a loader-specific implementation detail.
- Implementations may be package-private if only the package needs to construct them.
- Use interface types at public call sites; use concrete types only inside initialization or implementation code.
- Do not create interfaces for a single private implementation without an existing substitution or extension need.
- Do not put platform-specific APIs in `common`.
- Put loader-specific access behind `iPlatform` or a loader adapter.
- Use existing interfaces and overloads before adding a parallel abstraction.

## 3. Use existing solutions

Do not reinvent an existing library, Minecraft, loader, or framework feature.

Required solution order:

1. Minecraft APIs.
2. The existing project abstraction.
3. The active loader API.
4. A dependency already present in the repository.
5. A new implementation only after these options are demonstrably insufficient.

Examples:

- Use Minecraft `SavedData` for network persistence.
- Use Minecraft registries and block states for registered objects.
- Use loader capabilities or Fabric transfer storage through platform adapters.
- Use `HolderLookup.Provider`, `CompoundTag`, and existing `iNBT` contracts for serialized data.
- Use `Multimap`, `Map`, `Set`, and Java collections unless the project already proves a specialized structure is necessary.
- Use mixins only for behavior that cannot be reached through normal events or APIs.

New dependencies require a concrete reason. If a standard Java or Minecraft solution works, do not add a library.

## 4. Less code, but not less clarity

Find the smallest implementation that is complete, understandable, and testable.

- Remove duplicated logic through a small helper or existing abstraction.
- Do not add speculative parameters, flags, extension points, or future classes.
- Do not add an abstraction until the duplicated behavior or alternate implementation is real.
- Prefer immutable records for small value objects.
- Prefer `final` concrete classes when subclassing is not part of the contract.
- Prefer switch expressions and pattern matching for closed type families.
- Prefer constructor or factory validation over a later state exception.
- Use early returns and guard clauses instead of deeply nested conditions.
- A method is too large when it mixes validation, discovery, mutation, indexing, persistence, and reporting. Split it only along real responsibilities.
- Delete dead code and stale tests when an implementation replaces an old API.

The goal is not the lowest line count. The goal is the lowest understandable total amount of code needed to solve the real problem.

## 5. Performance is a first-class requirement

The wire network must remain efficient under large networks and repeated block updates.

### Do not work on every block

- Route calculations must start from relevant endpoints or changed regions.
- Do not rescan the entire level and do not repeatedly scan blocks that cannot contribute storage.
- Cache only results with complete invalidation.
- Invalidate on source, storage, block, wire, entity, or chunk changes that can affect the result.
- Never retain stale route or connectivity data after an invalidating change.

### Avoid loading terrain

- Never load chunks solely to inspect a network route or wire shape.
- Use `getChunkNow` or the equivalent available-chunk API for server outline checks.
- Treat unavailable chunks as unavailable for routing.
- Chunk unload and reload behavior must preserve persisted membership without scanning.

### Minimize allocation

- Avoid allocating a copy on every render or lookup when a result can be cached safely.
- Return immutable snapshots only at public boundaries where mutation risk exists.
- Reuse small, well-defined value objects when their identity and equality are stable.
- Do not build an unbounded collection for one lookup.
- Pre-size collections when the final size is known and inexpensive to calculate.
- Prefer streaming only when the stream is the public API or the operation is naturally lazy.

### Keep event work small

- Block changes must update only the affected source and adjacent network membership.
- Recalculate routes only after connectivity or endpoints actually changed.
- Rebuild indexes incrementally for source removal and addition.
- Chunk callbacks must maintain membership without resident block scans.
- Entity movement must refresh only the entity source and affected routes.

### Complexity rules

- Know the expected time and memory cost of a graph traversal.
- Do not use nested all-pairs searches unless the network size is small and the operation is rare.
- Use a visited set for graph and face traversal.
- Separate wire-face identity from block position identity when both support and face matter.
- Do not search resources by repeatedly converting or wrapping the same storage.
- Profile or benchmark before replacing a proven structure with a more complex one.

## 6. Network and thread boundaries

- Network mutation APIs must be called from the server thread.
- Client code may render or cache geometry but must not mutate server membership.
- `SavedData` changes must call the Minecraft dirty mechanism.
- Block position identity must include the dimension.
- Chunk membership must remain independent of whether terrain is currently active.
- Storage handles must remain runtime objects unless serialization is intentionally designed and tested.
- Persist only stable IDs or source identity. Persisting live capability objects is forbidden.
- Restore only deterministic network state; rediscover live storage handles after load.

## 7. Source and storage rules

- `iSource` implementations must define consistent `equals` and `hashCode` behavior.
- Source identity must survive the source's lifetime and include the minimum stable identity needed.
- Block sources include exact dimension and position.
- Chunk sources include exact dimension and chunk position.
- Entity sources include entity UUID and type.
- Item stack sources include item and components, not stack count.
- Storage discovery must prefer the existing platform adapter before the vanilla fallback.
- A `ChunkSource` must never register a storage handle.
- A source belonging to another level must be rejected.
- Partial removal must preserve unrelated sources and storage handles.

## 8. Resource transfer rules

No transfer code may execute a move until its destination and source behavior are understood.

- Always prefer `simulate` before mutation when the API supports it.
- Account for partial transfers.
- Never assume that requested amount equals transferred amount.
- Preserve item identity and data components.
- Keep transfer planning separate from transfer execution.
- Keep rules resource-specific but routing and scheduling loader-neutral.
- Do not use slot assumptions in a generic `iUniStorage`.
- Do not add resource-type behavior to `WireRoutes`.

The existing transfer pipeline is the contract:

1. select source storages;
2. select resource stacks;
3. select destination storages;
4. determine transfer rate.

Do not invent a second transfer pipeline without replacing or extending this one.

## 9. Serialization rules

- Use `iNBT` and source-specific save/load implementations for project data.
- Use stable string keys that describe their value.
- Use packed block positions or chunk positions only when the existing format and tests support it.
- Include the dimension for exact positions.
- Never store generated Java object addresses or runtime-only handles.
- Loading unknown source or network types must be explicit and logged.
- A loader failure must not create a valid-looking network with invented membership.
- Legacy data support must be isolated and covered by a compatibility test.

## 10. Loader integration rules

- Keep loader entry classes small.
- Put loader registration in loader event/registration code.
- Put loader capability access in the matching platform helper or adapter.
- Register common types once in `UwuModCommon.init`.
- Use `iPlatform` for loader differences that common code genuinely needs.
- Do not duplicate common network logic between Fabric, Forge, and NeoForge.
- Keep loader-specific mixins isolated in their loader resources.
- Verify each loader against the shared unit and GameTest paths.

## 11. Code style

Follow the existing Java style unless a source file is being substantially revised:

- Four-space indentation.
- Braces on the same line for classes and methods.
- `final` for fields that are not reassigned.
- `var` is acceptable for a clearly inferred local variable.
- Avoid `var` when the concrete type is important to the API or review.
- Use `Objects.requireNonNull` or explicit `IllegalArgumentException` checks at public boundaries.
- Use pattern matching switch expressions for closed source and state types.
- Use `this` only when a parameter or local name would otherwise hide a field.
- Name collections for what they contain:
  - `sources`, `storagesBySource`, `perBlock`;
  - not `map`, `list`, or `data` unless the type itself is the domain.
- Name booleans and predicates as yes/no questions:
  - `isInventory`, `belongsToLevel`, `canBeReplaced`.

## 12. Unit testing

Tests must explain important behavior, not chase branch coverage.

### Cover these only when the behavior is complex or likely to regress

- Graph and route behavior.
- Source identity and equality.
- Network index consistency.
- Persistence and restore.
- Partial storage extraction/insertion.
- Simulated versus real transfer behavior.
- Ambiguous or terminal wire behavior.
- Chunk unload/load and missing-chunk behavior.
- Loader adapter behavior that differs from the common fallback.

### Do not test

- Trivial getters and setters.
- Framework behavior already guaranteed by Minecraft or Java.
- Every branch in a simple switch or mapper.
- Private implementation details that can change without changing behavior.
- Constants, fluent builders, and generated registries solely for test coverage.

### Test style

- Use JUnit 5.
- Bootstrap Minecraft once when the behavior requires registries or components.
- Write test names as behavior statements:
  - `terminalCannotBridgeTwoWireComponents`
  - `oppositeFacesNeedACornerToConnect`
- Use simple fixtures and direct assertions.
- Prefer one important invariant in a test to many unrelated assertions.
- Test a mismatch in expected behavior with an assertion that would fail on the old implementation.
- Reconcile stale tests with current APIs instead of adding tests for classes that no longer exist.

## 13. Change discipline

For every change:

1. Identify the public behavior or invariant being changed.
2. Read the current interface and implementation before editing.
3. Search for existing helpers or APIs with the same responsibility.
4. Make the smallest complete implementation.
5. Add or update only the focused tests needed to prove important behavior.
6. Verify common and affected loader modules.
7. Update directly related documentation.
8. Remove stale code and stale tests from the replaced implementation.

Do not introduce a broad rewrite for a local bug. Do not fix unrelated technical debt in the same change unless it directly blocks the requested behavior.
