# Spike: can a stand-in player hold, aim and fire a revolver?

Written from the code only: NTGL 3.2.0 and Create: Gunsmithing 1.4.9, decompiled from the pinned jars. **No prototype
was run.** The PRD's one-day spike (10.5) still needs the prototype at the end of this page.

## Answer

Build the killcam in **first person, with our own hand renderer that calls NTGL's gun renderer**. NTGL's gun model and
animator accept any `LivingEntity`. What is tied to the local player is the code around them: placement, aim progress,
arm skin and a few timers. We replace that code and do not try to fool it.

Keep the over-the-shoulder camera as the fallback. It is not free either: see "Third person".

## First person

| Step | Class | Whose state it uses |
|---|---|---|
| Hand event | `WeaponRenderingHandler.onRenderOverlay(RenderHandEvent)` | Local player only |
| Sway, bobbing, equip | `WeaponRenderingHandler.apply*Transforms` | Local player. Bobbing uses the camera entity. Private methods |
| Aim position | `applyIronSightTransforms`, from `AimingHandler.getNormalisedAdsProgress()` | One local tracker |
| Draw the gun | `WeaponRenderingHandler.renderWeapon(entity, stack, ...)` | **Any entity**, public |
| Model | `DynamicGeoItemRenderer.getAnimator(entity, transform, stack)` | **One animator per entity** and transform |
| Animation choice | `WeaponAnimator.animate()`, `RevolverAnimator` | Mixed, see below |
| Arms | `ArmedModelRenderer.renderArms`, `GeoRenderUtils.renderArm` | Local player's skin and armour |

What `WeaponAnimator` reads to choose an animation:

| State | Source | For a stand-in |
|---|---|---|
| Firing | `ClientShootingHandler.SHOOTING_TRACKERS`, by entity and hand | Private map, needs an accessor |
| Reloading | `ModSyncedDataKeys.RELOADING_*`, by entity id | Can be set on the client |
| Chamber turn | `WeaponAnimator.tick()`, when the cooldown equals the fire rate | Follows from the tracker, with one catch below |
| Equip, charge, inspect | `ClientEquipHandler`, `ShootingData`, `ClientHandler` | One value per hand, always the local player's |

### Blockers

1. **Do not call `ClientShootingHandler.fire()` for a stand-in.** It is the only code that adds a tracker, but it also
   sends `C2SMessageShoot` to the server and posts `GunFireEvent`, which kicks the local camera. Add the tracker
   through a small accessor mixin.
2. **`WeaponAnimator.tick()` uses the wrong entity.** It asks the renderer for the *last entity drawn*, and the
   renderer is shared by everyone holding that gun. If another revolver is drawn after ours, our chamber and fire rate
   follow that player. Draw the stand-in's hand last, or hide other revolvers. A mixin is the sure fix.
3. **Aim progress has no entity.** The first-person aim transform uses the local tracker. We need our own aim
   transform, driven by the recording, using `PropertyHelper.getIronSightCamera` and `getSightAnimations`.
4. **Arms wear the viewer's skin.** `renderArm` takes the skin from the local player. Hide them with NTGL's
   `renderHands` client setting and draw our own, or redirect the skin with a mixin.
5. **Shared timers leak in.** If the viewer was equipping or charging when they died, the stand-in shows it. Wait for
   those timers to end or clear them.

### Clean up

- Animators are cached by entity in a private map and are never removed, along with a tick callback. Reuse one stand-in
  per killcam slot.
- `DataKey` entries are never removed by NTGL. Remove ours with `getData().remove(id)`.
- In singleplayer the client and server share the same static `DataKey` maps, and new values are broadcast. Use an
  entity id no real entity can have.

## Third person

- `ItemInHandLayerMixin` and `LivingEntityModelMixin` work for any humanoid entity, so a stand-in will hold the gun.
- **The gun model never plays its shot animation for other players,** because only the local player gets a tracker.
  Real players have this problem today, not just stand-ins.
- The visible shot is a body animation, `PlayerAnimations.playFireAnimation(player, hand)`. We can call it for a
  stand-in. It does nothing unless the PlayerAnimator mod is installed.
- `OneHandedPose` ignores aim progress, so aiming a revolver looks the same as holding it.
- With a walk position of exactly 0, `LivingEntityModelMixin` resets both arms to straight down. Give the stand-in a
  small non-zero walk position.

## Recommended build

1. Create a client-only `RemotePlayer` with the killer's profile and a reserved id, and set the camera to it.
2. Cancel `RenderHandEvent` at the highest priority while a killcam plays, so NTGL and vanilla draw no hand.
3. Apply our own aim, bob and sway from the recording, then call `renderWeapon(standIn, stack,
   FIRST_PERSON_RIGHT_HAND, ...)`.
4. For each recorded shot, add a tracker through the accessor. For reloads, set the data key.
5. Draw arms with the killer's skin.

This needs two small mixins: the tracker accessor and the last-entity fix. A third is needed only if we redirect the arm
skin.

**Switch to over-the-shoulder if** the prototype cannot line up the sights, or the animator needs more than these mixins.

## Read from code, and still unproven

**Read from code:** every class, field and method behaviour named above.

**Needs a running prototype:**

- `RenderHandEvent` still fires, once per hand, when the camera entity is a stand-in.
- The gun lines up with the sights using our own transform.
- The hold, shot, chamber and reload animations play for the stand-in and restart correctly.
- GeckoLib runs on real time, so check slow motion, pausing and skipping.
- The stand-in works whether or not it is added to the level. Third-person aim progress needs its `PlayerTickEvent`.
- Behaviour with Iris: NTGL draws no arms at all when Iris is loaded.
- Memory over many killcams.

**Prototype, in order:** draw a held revolver for the stand-in, add one tracker and watch the shot, then add aiming.
Stop and use the fallback if the first two do not work within half a day.
