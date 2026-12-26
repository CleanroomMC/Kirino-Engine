# Foundation Stabilization & Rendering Integration Roadmap

This is a roadmap for now, not necessarily a long-term general purpose one.

One major pain point of Kirino for now is that:
- A wide range of infrastructure is required to support higher level feature development,
  but it needs polishing
- Higher level features/abstractions remain WIP so we can't take over vanilla rendering, blocking
  a majority of APIs

> Note:<br>
> Since we only patch and delegate one major vanilla render call and apply the Strangler Pattern,
> everything must be at least ready and tested to enable the delegation.
> Otherwise, debugging would be hellish due to the error-prone nature of Minecraft patches.

**Goals**:
- Stabilize GL abstractions and ECS as independently usable foundations before expanding higher level rendering
- Minecraft renderer replacement remains deferred

> Example:
> ImmediateClientServices, ICS, is a good way of exposing APIs without relying on the engine lifecycle,
> which is not blocked by the delayed vanilla render delegation.

**FAQ**:
- Why not simply build the higher level features and migrate to future infrastructure later?
  - Kirino focuses on architecture
  - Low level infrastructure is intended to be consumed outside the engine as well, like GL, ECS

---

## 1. Current Architectural Challenges

### 1.1. Implicit Architectural Dependencies

Even when planned subsystems are implemented, they expose gaps in existing abstractions. 
Fixes can span multiple layers, making isolated work and parallel contributions difficult.

Direction:
- Prefer coherent abstractions over feature-specific workarounds
- Stabilize subsystem contracts before expanding
- Delay parallel work when major design decisions remain unresolved

### 1.2. Lifecycle Dependency Inversion

The GL shader debug layer needs engine lifecycle coordination, 
but that is tied to the unfinished engine runtime and requires Minecraft integration. 
This can block foundational work on unrelated high-level changes.

Direction:
- Foundational subsystems should work without the high-level rendering lifecycle
- Presumably move foundational APIs to ICS

---

## 2. GL Abstraction Stabilization

**Goal**: Provide independently usable GL infrastructure with broad API coverage

**Status**: (mostly done)
- [x] Polish Buffer, Texture, Framebuffer, VAO
- [x] Shader reflection
- [ ] Resource binding planner, e.g. TextureUnitPlanner
- [ ] Polish shader debug infrastructure
- [ ] Make shader debug usable outside the engine runtime

The binding planner & shader debug layer require a significant amount of work but aren't urgent.
Expect ~90% of Minecraft rendering scenarios to be covered with the current GL abstraction layer.

---

## 3. ECS Stabilization and Runtime Independence

**Goal**: Make ECS independently usable

**Status**: Applications can call `CleanECSRuntime.create(eventBus, logger)` without starting `KirinoEngine`.

## 3.1. Runtime Ownership

- [ ] Separate ECS definitions and registration
  - `RuntimeBootstrap` still registers schemas and jobs through Forge events during `create()`, while `newSession()` reuses those definitions.
- [x] Support multiple independently constructed ECS instances
  - Sessions can outlive their parent and handle `quiesce()`, `reset()`, and `close()` independently.
- [ ] (For WIP Renderer) Make world creation, execution, and disposal independent of engine runtime
  - `McSceneViewState` resets a dedicated ECS session on world changes, but the engine still supplies scene resources and drives updates.
- [ ] (Follow Up) Expose Minecraft world creation callbacks, chunk callbacks, etc.
  - `WorldControl` installs chunk load and unload callbacks internally.

## 3.2. Entity and Storage Semantics

- [x] Establish SoA-based component storage
- [x] Implement archetype based organization
- [x] Support deferred entity operations and generation-based handles
- [x] Support component queries and archetype migration
- [x] Review handle generation validity and concurrent access
  - Tests cover stale handles, generation exhaustion, and concurrent attempts to destroy the same entity.
- [ ] Implement off-heap `MemorySegment`-based archetypes
  - Generated codecs access primitive arrays for ordinary fields and a heap-backed `ByteBuffer` for each `@Packed` group.
- [x] Implement lifecycle and storage regression tests

## 3.3. Job Execution and Synchronization

- [ ] Enforce flush boundaries for the full duration of each system update
  - `EntityManager` blocks flushes while jobs hold storage, and `MinecraftScene` checks its own flows separately.
- [ ] (Easy) Implement system execution MultiFlow (see SingleFlow for references)
- [ ] (Hard & Time Consuming) Implement system execution scheduler (see https://github.com/CleanroomMC/Kirino-Engine/pull/8)
  - [ ] Component access chain read/write granularity, like `position.xyz.z | write` doesn't conflict with `position.xyz.y | write`
    - `@JobDataQuery` resolves each field path to a primitive column but does not declare read or write access.
  - [ ] Find a proper algorithm to schedule the system execution (offline scheduling: build once & no demand on dynamic rebuild)
    - `SingleFlow` sorts explicit barriers at build time and supports exactly one system.
- [ ] Prevent and warn about potential race conditions inside active jobs? (If possible)
  - Workers process disjoint rows within a job, but callers still have to synchronize conflicting accesses across jobs.
- [x] Stabilize job scheduling and data injection APIs
  - The scheduler validates external inputs at launch and estimates each occupied row's workload once.
- [x] Validate failure propagation
  - Tests cover worker and callback failures, partial submission, cancellation, and cleanup after failure.
- [x] Add concurrency stress tests, benchmark ECS operations, and optimize hot paths
  - JMH covers command contention, bulk creation with and without preallocation, and direct column copies during migration.

---

## 4. Engine Lifecycle Decoupling

Planned work:
- [ ] Separate infrastructure enablement, Engine lifecycle activation, and Render Delegate activation
  - `KirinoConfig.isEnabled()` still requires both `enable` and `enableRenderDelegate` for engine startup.
- [ ] Keep GL and ECS usable while the Render Delegate is disabled
  - Clients can use `ImmediateShaderAccess.fromSourceLoader` and `CleanECSRuntime.create` outside the engine lifecycle.
- [ ] Move useful utilities to ICS

---

## 5. Minecraft Rendering Takeover

**Status**: Deferred

Takeover adds compatibility work involving Minecraft rendering behavior, Forge hooks, 
third-party modifications, external OpenGL state, fallback behavior, and failures outside Kirino.
Other subsystems mentioned above must be implemented and polished before it.

## 5.1. Development-Only Takeover

This is about when we start working on the actual vanilla renderer replacement.

**Entry requirements**:
- [ ] (Section 2,3) GL and ECS foundations meet their usability milestones
- [ ] (Section 4) Engine lifecycle is decoupled
- [ ] ([Engine Overview/Terrain Rendering](engine_overview.md)) SceneType abstraction is done
- [ ] Vanilla rendering path is wired back to the delegated render call with SceneType integrated
- [ ] A test scene is created and works through Kirino's pipeline
  - Tests cover world changes, scene failures, and meshlet buffer growth in isolation.

## 5.2. Directions

Definitely not finalized.

- Meshlet based rendering and GI for near scene
- [NAADF](https://github.com/cg-tuwien/NAADF) voxel ray tracing for far scene

---

## Future Ideas

- GPU-Driven Terrain Rendering (Partially implemented in [PR7](https://github.com/CleanroomMC/Kirino-Engine/pull/7); Requires 5.1 as a prerequisite)
  - GPU-based meshlet clustering
  - Explore meshlet based lighting techniques (GI)

- Visibility Buffer Rendering (Requires 5.1 as a prerequisite)
  - Replace traditional G-buffer rendering with a visibility buffer
  - Investigate deferred material evaluation

- SDF-Based Ambient Occlusion (Can be developed in parallel; Requires 5.1 for integration)<br>
  `Note: Integration cost is relatively low as it's more about algorithms and procedures`
  - Generate voxel occupancy fields for arbitrary world geometry
  - Investigate SDF-based AO, self-occlusion, and approximate GI

- GPU Model Voxelization (Related to SDF-Based Ambient Occlusion)

- NAADF voxel tracing (Prototype implemented already; Requires 5.1 for further exploration)

- General-Purpose Animation Framework (Can be developed in parallel; Requires 5.1 for integration)<br>
  `Note: Integration cost might be high as we will want everything related to rendering to go through the engine lifecycle`
  - Develop a reusable animation system supporting forward and inverse kinematics (FK/IK)
  - Explore skeletal animation, blending, and alternatives to GeckoLib

- Engine Editor GUI (Can be developed in parallel; Requires SimpleText & SimpleGUI which are mostly done)
  - Polishing SimpleText & SimpleGUI is wanted during the development of Engine Editor GUI
  - Develop a Document/Database oriented editor UI framework that has first class undo support

- Advanced Shader Debugging & Diagnostics (Requires 2/Shader Debug as a prerequisite)
  - Explore buffer inspection, debugging visualization, etc. (Requires Engine Editor GUI)

- Advanced Post-Processing & Temporal Techniques (Can be developed in parallel; Requires lots of things for integration)<br>
  `Note: Post-processing pipeline has been polished once and is ready to be expanded`
  - Investigate framebuffer upscaling/downscaling, motion vectors, and temporal reconstruction
  - Develop reusable image-processing algorithms independently of the main rendering pipeline

- Extensible Asset System (Can be developed in parallel; Slightly requires Engine Editor GUI)
  - Able to serialize "non-serializable" object references like Model, Texture, etc.
  - First class stale value support (less hassle for field renaming)
  - Generate assets from code (e.g. reflection scanning)
  - Engine Editor GUI integration
