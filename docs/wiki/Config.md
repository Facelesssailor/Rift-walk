Server settings are in `riftwalk-server.toml`:

- `rangePerSpellPower`, `grandRangePerSpellPower`: how far the spells reach
- `manaPer1000Blocks`, `crossDimensionMana`: the extra costs
- `allowCrossDimension`, `requireVisited`, `dimensionBlacklist`: dimension travel
- `carryPets`, `carryPartyMembers`, `partyCarryRadius`: who rides along with Grand Rift
- `respectClaims`, `opsBypassClaims`: claimed land
- `pullNearbyEntities`: rifts tugging at nearby items and mobs
- `lightningEffects`: visual vanilla lightning strikes (off by default)
- `skyRiftAtmosphere`, `skyRiftNightGlow`: the sky round an open tear
- `skyRiftWorldEffects`, `skyRiftLightGravity`, `skyRiftWind`, `skyRiftCrystals`, `skyRiftArrivals`: the ground under it
- `beamDamage`, `beamUnmaking`: whether the Spire's and Destabilizer's beams burn, and whatever dies in them comes apart
- `spireEffects`: how much of the Spire's effects to draw (2, 1 or 0)
- the `projector`, `lance` and `spire` sections: power, costs, timings, overloads and the rest
- `logConsoleActivity` (in `debug`): log console placement and syncing, for troubleshooting (off by default)

Base mana cost, cooldown and max level are in Iron's own spell config.

## Effects

The client effects section has `screenLight`, `heatShimmer`, `screenShake`, `impactFrames` and `oneSidedRifts`. See [[Visual Effects]].
