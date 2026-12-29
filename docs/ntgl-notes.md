# NTGL 3.2.0 against the PRD

Read from the pinned jars (`ntgl-1.21.1-3.2.0.jar`, `create-gunsmithing-1.21.1-1.4.9.jar`), decompiled. The public
1.21.1 source branch says 3.1.8, so trust the jar. Nothing here was tested in play unless it says so.

## Wrong or incomplete in the PRD

- **Crouch and reload (4.5).** Reload already works while crouching with an empty off hand.
  `InputHandler.reloadUnload` picks the off hand to build its menu, but then calls
  `ClientReloadHandler.startReloading(mode)`, which has no hand argument and tries the main hand first. What is lost is
  the ammo type menu for guns with several modes.
  These are really affected:
  - Unload sends the off hand to the server.
  - Ammo select reads the off hand.
  - Attachments, inspect, fire mode and tips do nothing. Their clicks stay queued in the key binding, so the action
    can fire later, when crouch is released.
- **V key (4.5, 7).** The shipped `flintlock.json` accepts `cgs:bayonet`, and that attachment turns the extra-attack
  mode (V) into a melee attack. The flintlock is in two loadouts. V is only free while loadouts leave the bayonet off.
  The launcher takes `cgs:big_bayonet`, which does the same.
- **Friendly fire (8).** NTGL does have a check. `ProjectileEntity.rayTraceTargets` drops a hit when
  `shooter.canHarmPlayer(target)` is false, and vanilla answers that from scoreboard teams and the PvP setting.
  NTGL melee skips allies too (`MeleeTracker`, `isAlliedTo`). Test explosions separately.
- **`GunProjectileHitEvent` (8).** It does fire before damage, and entity hits do carry
  `ExtendedEntityRayTraceResult.isHeadshot()`. Also:
  - It fires with a `MISS` block result on ticks where a bullet hits nothing. Filter on the result type.
  - A piercing bullet fires it once per target.
  - Bullets post it on the server only.
  - Hits the friendly fire check drops never reach it.
  - It covers projectiles and beams, not NTGL melee.

## Confirmed

- **`improvedHitboxes` (6.1)** is off by default, keeps 20 ticks and rewinds by ping. The three gaps in the PRD are
  real. It is also read once at startup to register its listener, so changing it needs a restart.
- **Crouch means off hand** for the actions listed above, through the held sneak key, not the crouching pose.
- **V** is `key.ntgl.melee` (the constant is `KEY_ADD_ATTACK`).

## Worth knowing

- **Boxes are generous.** `growBoundingBoxAmount` defaults to 0.3, so a body or head that is missed is tested again
  0.3 blocks wider on each side. That doubles a player's width. Decide on it before balancing guns.
- **Headshot reach.** A headshot only counts if it lands less than 0.5 blocks from the body hit. That is why our prone
  head box sits at 0.5 forward and not at the drawn 0.6.
- **Player head box.** `registerHeadshotBox` is a `putIfAbsent` and NTGL registers the player first, so the API cannot
  replace it. We wrap the lookup with one optional mixin (`technicamove.ntgl.mixins.json`).
- **Rewound headshots.** Our head box uses the current phase, like NTGL's uses the current pose. Lag compensation in
  `technicafps` must pass the rewound phase and body yaw to `HeadBoxes.forPhase`.
- **AIMING on the client.** NTGL sets the key locally at once, but the server echoes it back to the shooter. A quick
  re-aim can read false for a round trip. We use `AimingHandler.isZooming()` for the local player.
