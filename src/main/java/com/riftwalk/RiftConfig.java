package com.riftwalk;

import java.util.List;
import java.util.function.Supplier;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

public class RiftConfig {
   public static final ModConfigSpec SPEC;
   public static final IntValue RANGE_PER_SPELL_POWER;
   public static final IntValue GRAND_RANGE_PER_SPELL_POWER;
   public static final BooleanValue GRAND_CARRY_PETS;
   public static final BooleanValue LOG_CONSOLE_ACTIVITY;
   public static final ModConfigSpec.DoubleValue GATE_VOLUME;
   public static final BooleanValue GRAND_CARRY_PARTY;
   public static final DoubleValue PARTY_CARRY_RADIUS;
   public static final BooleanValue RESPECT_CLAIMS;
   public static final BooleanValue OPS_BYPASS_CLAIMS;
   public static final IntValue MANA_PER_1000_BLOCKS;
   public static final IntValue CROSS_DIMENSION_MANA;
   public static final BooleanValue ALLOW_CROSS_DIMENSION;
   public static final BooleanValue REQUIRE_VISITED;
   public static final BooleanValue LIGHTNING_EFFECTS;
   public static final BooleanValue ONE_SIDED_RIFTS;
   public static final BooleanValue HEAT_SHIMMER;
   public static final IntValue PROJECTOR_CAPACITY;
   public static final IntValue PROJECTOR_MAX_INPUT;
   public static final IntValue PROJECTOR_OPEN_COST;
   public static final DoubleValue PROJECTOR_COST_PER_BLOCK;
   public static final IntValue PROJECTOR_CROSS_DIM_COST;
   public static final IntValue PROJECTOR_UPKEEP;
   public static final IntValue PROJECTOR_OPERATING_DRAW;
   public static final IntValue PROJECTOR_ESTOP_SECONDS;
   public static final IntValue PROJECTOR_MAX_RANGE;
   public static final IntValue PROJECTOR_HARD_LIMIT;
   public static final IntValue PROJECTOR_OVERLOAD_SECONDS;
   public static final DoubleValue PROJECTOR_OVERLOAD_EXPLOSION;
   public static final DoubleValue PROJECTOR_COIL_BREAK_CHANCE;
   public static final IntValue PROJECTOR_REBUILD_SECONDS;
   public static final IntValue PROJECTOR_BROWNOUT_SECONDS;
   public static final BooleanValue PROJECTOR_NEEDS_FIELD;
   public static final IntValue DESTABILIZER_CAPACITY;
   public static final IntValue DESTABILIZER_MAX_INPUT;
   public static final IntValue DESTABILIZER_DRAW;
   public static final IntValue DESTABILIZER_RANGE;
   public static final IntValue DESTABILIZER_RADIUS;
   public static final IntValue DESTABILIZER_ESTOP_SECONDS;
   public static final BooleanValue DESTABILIZER_ANOMALIES;
   public static final BooleanValue DESTABILIZER_SCREEN_WARP;
   public static final IntValue DESTABILIZER_SPINUP;
   public static final IntValue DESTABILIZER_INTERFERENCE_RANGE;
   public static final BooleanValue DESTABILIZER_MUFFLE;
   public static final IntValue DESTABILIZER_INTERFERENCE_SECONDS;
   public static final IntValue DESTABILIZER_INTERFERENCE_DRAW;
   public static final IntValue DESTABILIZER_COLLAPSE_SECONDS;
   public static final DoubleValue PROJECTOR_RUPTURE_CHANCE;
   public static final IntValue PROJECTOR_RUPTURE_SECONDS;
   public static final DoubleValue PROJECTOR_CASCADE_CHANCE;
   public static final IntValue PROJECTOR_CASCADE_DELAY;
   public static final DoubleValue PROJECTOR_FUEL_MULTIPLIER;
   public static final DoubleValue KINETIC_FE_PER_RPM;
   public static final DoubleValue KINETIC_STRESS_PER_RPM;
   public static final BooleanValue PULL_NEARBY;
   public static final ConfigValue<List<? extends String>> DIMENSION_BLACKLIST;
   public static final BooleanValue LANCE_ENABLED;
   public static final BooleanValue LANCE_ORBITAL;
   public static final DoubleValue LANCE_DAMAGE;
   public static final IntValue LANCE_SHOT_COST;
   public static final IntValue LANCE_SEEK_COST;
   public static final IntValue LANCE_COOLDOWN;
   public static final IntValue LANCE_LOCK_SECONDS;
   public static final BooleanValue LANCE_HITS_PLAYERS;
   public static final IntValue LANCE_HIDE_DEPTH;
   public static final DoubleValue LANCE_STOPPED_BY;
   public static final IntValue LANCE_PANEL_RANGE;
   public static final BooleanValue LANCE_HITS_CREATURES;
   public static final IntValue LANCE_CREATURE_CHUNKS;
   public static final IntValue LANCE_CREATURES_PER_PLAYER;
   public static final IntValue LANCE_CREATURES_LISTED;
   public static final BooleanValue LANCE_HITS_BOSSES;
   public static final BooleanValue SPIRE_ENABLED;
   public static final BooleanValue BLOOM;
   public static final BooleanValue IMPACT_FRAMES;
   public static final IntValue MACHINE_EFFECTS;
   public static final DoubleValue SCREEN_SHAKE;
   public static final BooleanValue SCREEN_LIGHT;
   public static final BooleanValue VEIL_LIGHTS;
   public static final BooleanValue SKY_ATMOSPHERE;
   public static final IntValue SKY_NIGHT_GLOW;
   public static final BooleanValue BEAM_DAMAGE;
   public static final BooleanValue BEAM_UNMAKING;
   public static final BooleanValue ADDON_CONTROLS;
   public static final BooleanValue TEAR_WORLD;
   public static final BooleanValue TEAR_GRAVITY;
   public static final BooleanValue TEAR_CRYSTALS;
   public static final BooleanValue TEAR_ARRIVALS;
   public static final BooleanValue TEAR_WIND;
   public static final IntValue SPIRE_EFFECTS;
   public static final IntValue SPIRE_CAPACITY;
   public static final IntValue SPIRE_MAX_INPUT;
   public static final IntValue SPIRE_TAP;
   public static final BooleanValue SPIRE_OVERLOADS;
   public static final IntValue SPIRE_OVERLOAD_AFTER;
   public static final IntValue SPIRE_OVERLOAD_SECONDS;
   public static final IntValue SPIRE_PORT_OUTPUT;
   public static final IntValue SPIRE_STARTUP_SECONDS;

   public static void migrate(ModConfig var0) {
      if (var0.getSpec() == SPEC) {
         try {
            boolean var1 = false;
            if ((Integer)PROJECTOR_OPERATING_DRAW.get() == 64) {
               PROJECTOR_OPERATING_DRAW.set(96);
               var1 = true;
            }

            if ((Integer)PROJECTOR_UPKEEP.get() == 8) {
               PROJECTOR_UPKEEP.set(12);
               var1 = true;
            }

            if (var1) {
               SPEC.save();
            }
         } catch (RuntimeException var2) {
            RiftWalkMod.LOGGER.warn("Couldn't update old Rift Walk config defaults", var2);
         }
      }
   }

   public static <T> T get(ConfigValue<T> var0) {
      try {
         return (T)var0.get();
      } catch (IllegalStateException var2) {
         return (T)var0.getDefault();
      }
   }

   public static <T> T get(Supplier<T> var0, T var1) {
      try {
         return (T)var0.get();
      } catch (IllegalStateException var3) {
         return (T)var1;
      }
   }

   static {
      Builder var0 = new Builder();
      var0.push("range");
      RANGE_PER_SPELL_POWER = var0.comment(
            new String[]{
               "Blocks of range per point of spell power. Default spell power is 4 at level 1 and 20 at level 5,",
               "so 250 gives 1,000 blocks at level 1 and 5,000 blocks at level 5 (Ender spell power gear raises it further). Was 500 before 0.3.7.5."
            }
         )
         .defineInRange("rangePerSpellPower", 250, 1, 1000000);
      GRAND_RANGE_PER_SPELL_POWER = var0.comment(
            new String[]{
               "Grand Rift: blocks of range per point of spell power. Default spell power is 10 at level 1 and 20 at level 3,",
               "so 1000 gives 10,000 blocks at level 1 and 20,000 blocks at level 3 (Eldritch spell power raises it; the spell is Eldritch since 0.3.7.5)."
            }
         )
         .defineInRange("grandRangePerSpellPower", 1000, 1, 1000000);
      var0.pop();
      var0.push("mana");
      MANA_PER_1000_BLOCKS = var0.comment("Extra mana charged for every full 1,000 blocks travelled (charged when the rift opens).")
         .defineInRange("manaPer1000Blocks", 15, 0, 10000);
      CROSS_DIMENSION_MANA = var0.comment("Extra flat mana charged for tearing into a different dimension.").defineInRange("crossDimensionMana", 150, 0, 10000);
      var0.pop();
      var0.push("dimensions");
      ALLOW_CROSS_DIMENSION = var0.comment("Allow Rift Walk to travel to other dimensions.").define("allowCrossDimension", true);
      REQUIRE_VISITED = var0.comment("Players can only rift into dimensions they have visited before.").define("requireVisited", true);
      DIMENSION_BLACKLIST = var0.comment("Dimensions that can never be rift destinations, e.g. [\"minecraft:the_end\"].")
         .defineListAllowEmpty("dimensionBlacklist", List.of(), () -> "minecraft:the_end", var0x -> var0x instanceof String);
      var0.pop();
      var0.push("grandRift");
      GRAND_CARRY_PETS = var0.comment("Grand Rift carries the caster's tamed pets (within 12 blocks, not sitting) along with them.").define("carryPets", true);
      GRAND_CARRY_PARTY = var0.comment(
            new String[]{
               "Grand Rift carries other players along if they CROUCH near the caster (now, or in the last three seconds)",
               "when the rift swallows them: crouching = opting in. If Open Parties and Claims, FTB Teams or a vanilla",
               "scoreboard team is in use, only the caster's allies come along; otherwise anyone crouching nearby does."
            }
         )
         .define("carryPartyMembers", true);
      PARTY_CARRY_RADIUS = var0.comment("How close (blocks) a crouching party member must be to be carried.").defineInRange("partyCarryRadius", 8.0, 1.0, 32.0);
      var0.pop();
      var0.push("claims");
      RESPECT_CLAIMS = var0.comment(
            new String[]{
               "Respect land claims from Open Parties and Claims and FTB Chunks: you can only rift into unclaimed land,",
               "your own claims, or claims owned by members of your party. Rift shockwaves/pulls also don't move",
               "entities standing in any other claim, and the Rift Lance can't strike anything standing in one."
            }
         )
         .define("respectClaims", true);
      OPS_BYPASS_CLAIMS = var0.comment("Operators (permission level 2+) ignore claims when rifting.").define("opsBypassClaims", true);
      var0.pop();
      var0.push("riftProjector");
      PROJECTOR_CAPACITY = var0.comment("Rift Projector energy buffer (FE).").defineInRange("energyCapacity", 2000000, 10000, 1000000000);
      PROJECTOR_MAX_INPUT = var0.comment("Max FE per tick the projector accepts from cables.").defineInRange("maxEnergyInput", 20000, 1, 1000000000);
      PROJECTOR_OPEN_COST = var0.comment("Flat FE cost to open a rift.").defineInRange("openCost", 25000, 0, 1000000000);
      PROJECTOR_COST_PER_BLOCK = var0.comment("Extra FE per block of distance to the target (portal-scaled across dimensions).")
         .defineInRange("costPerBlock", 2.0, 0.0, 10000.0);
      PROJECTOR_CROSS_DIM_COST = var0.comment("Extra FE to open a rift into another dimension.").defineInRange("crossDimensionCost", 50000, 0, 1000000000);
      PROJECTOR_UPKEEP = var0.comment("FE per tick to keep a rift open. When the projector runs dry, the rift closes.")
         .defineInRange("upkeepPerTick", 12, 0, 1000000);
      PROJECTOR_ESTOP_SECONDS = var0.comment(
            new String[]{
               "Seconds the machine stays locked out after its emergency stop is pressed (it can't power up, and the Rift Lance",
               "can't fire). The breaker shuts it down with no lockout."
            }
         )
         .defineInRange("emergencyStopLockoutSeconds", 60, 0, 3600);
      PROJECTOR_OPERATING_DRAW = var0.comment(
            new String[]{
               "FE per tick the projector draws just to keep running (magnets, cooling, the chamber), from power-up",
               "until the rift closes. Added on top of the upkeep while a rift is open. If it runs dry, the machine shuts down."
            }
         )
         .defineInRange("operatingDrawPerTick", 96, 0, 1000000);
      PROJECTOR_MAX_RANGE = var0.comment(
            new String[]{
               "Safe range (blocks). Targets further away are allowed, but holding a rift open past this",
               "overloads the projector: the rift turns unstable and hurts what goes through, and the machine fails."
            }
         )
         .defineInRange("safeRange", 500000, 16, 30000000);
      PROJECTOR_HARD_LIMIT = var0.comment(
            new String[]{
               "Absolute furthest the projector can reach (blocks). Targets past this aren't accepted.",
               "Between the safe range and this limit the opening cost climbs until it needs the whole battery."
            }
         )
         .defineInRange("hardLimit", 1000000, 16, 30000000);
      PROJECTOR_OVERLOAD_SECONDS = var0.comment("Seconds an overloaded rift can stay open before the projector blows (0 = never).")
         .defineInRange("overloadSeconds", 60, 0, 3600);
      PROJECTOR_OVERLOAD_EXPLOSION = var0.comment("Strength of the overload blast. It hurts entities only; blocks are never damaged.")
         .defineInRange("overloadExplosionPower", 4.0, 0.0, 10.0);
      PROJECTOR_COIL_BREAK_CHANCE = var0.comment(
            new String[]{
               "Chance (0-1) that an overload blast tears the generator apart: the upper deck comes down, the chamber's",
               "glass bursts and a Resonance Coil burns out. A cascading failure always does."
            }
         )
         .defineInRange("coilBreakChance", 0.5, 0.0, 1.0);
      PROJECTOR_REBUILD_SECONDS = var0.comment(
            new String[]{
               "How long (seconds) the generator lies in ruins after tearing itself apart, before it has rebuilt itself.",
               "It can't open a rift or fire the Lance until then. 0 turns the wreck off: it just loses a coil and stands it up again."
            }
         )
         .defineInRange("meltdownRebuildSeconds", 60, 0, 3600);
      PROJECTOR_NEEDS_FIELD = var0.comment(
            new String[]{
               "Whether the Rift Generator needs a Rift Destabilizer's bubble before it can open a rift or fire the Lance.",
               "With this on, reality near the generator is too stable to punch through until a destabilizer in range is",
               "powered, switched on and at full strength; if the bubble drops while a rift is open, the rift pinches shut.",
               "Turn it off and the generator works on its own, as it did before the destabilizer existed."
            }
         )
         .define("needsDestabilizer", true);
      DESTABILIZER_CAPACITY = var0.comment("FE the Rift Destabilizer can store.").defineInRange("destabilizerCapacity", 400000, 1000, 100000000);
      DESTABILIZER_MAX_INPUT = var0.comment("FE per tick the Rift Destabilizer accepts.").defineInRange("destabilizerMaxInput", 10000, 1, 10000000);
      DESTABILIZER_DRAW = var0.comment("FE per tick the Rift Destabilizer burns while it is switched on.")
         .defineInRange("destabilizerDrawPerTick", 60, 0, 1000000);
      DESTABILIZER_RANGE = var0.comment("How far (blocks) from a Rift Generator's controller a destabilizer can stand and still cover it.")
         .defineInRange("destabilizerRange", 48, 8, 256);
      DESTABILIZER_RADIUS = var0.comment(
            new String[]{
               "Radius (blocks) of the bubble a Rift Destabilizer holds round a Rift Generator. It is centred between the",
               "generator and its rift point, and is never smaller than it takes to cover both."
            }
         )
         .defineInRange("destabilizerBubbleRadius", 45, 14, 128);
      DESTABILIZER_ESTOP_SECONDS = var0.comment(
            new String[]{
               "Seconds the Rift Destabilizer stays locked out after its emergency stop is pressed. Its breaker shuts it",
               "down with no lockout, but the bubble then takes a few seconds to fade; the emergency stop drops it at once."
            }
         )
         .defineInRange("destabilizerEmergencyStopSeconds", 30, 0, 3600);
      DESTABILIZER_ANOMALIES = var0.comment(
            new String[]{
               "Whether odd things happen inside a running bubble: dropped items drift up off the ground, creatures",
               "now and then slip a few blocks sideways, strange sounds come from nowhere, and every minute or so gravity",
               "lets go for a few seconds (everything inside falls slowly and jumps high). None of it does damage."
            }
         )
         .define("destabilizerAnomalies", true);
      DESTABILIZER_SCREEN_WARP = var0.comment(
            new String[]{
               "Whether a running bubble bends what you see. Its skin works as a lens: from outside, whatever is inside it",
               "is twisted and colour-fringed; from inside, the far distance only shimmers faintly and takes a violet cast.",
               "It also covers the violet haze that hangs at the skin and the stars that show through it by day from inside.",
               "The camera is never swayed or tilted. Turn this off if it bothers you, or if the lens clashes with another rendering mod."
            }
         )
         .define("destabilizerScreenWarp", true);
      DESTABILIZER_SPINUP = var0.comment(
            new String[]{
               "How long (seconds) a Rift Destabilizer takes from throwing its breaker to a full bubble: the rings spin up,",
               "the core opens, the beam fires, a seed of light forms at its tip and the bubble blooms out of it to the ground.",
               "Switching off takes about 40% as long."
            }
         )
         .defineInRange("destabilizerStartupSeconds", 25, 1, 600);
      DESTABILIZER_MUFFLE = var0.comment(
            new String[]{
               "Whether sounds on the other side of a Rift Destabilizer's skin are muffled: from outside, what goes on inside",
               "sounds dull and low; from inside, the world outside sounds far away. Client side."
            }
         )
         .define("destabilizerMuffleSounds", true);
      DESTABILIZER_INTERFERENCE_RANGE = var0.comment(
            new String[]{
               "Two running Rift Destabilizers belonging to different teams this close together (blocks) interfere:",
               "both bubbles flicker, neither can reach full strength, and both burn extra power. Teammates' never do. 0 turns it off."
            }
         )
         .defineInRange("destabilizerInterferenceRange", 64, 0, 512);
      DESTABILIZER_INTERFERENCE_SECONDS = var0.comment("How long (seconds) interfering destabilizers fight before the one with less power stored collapses.")
         .defineInRange("destabilizerInterferenceSeconds", 10, 1, 600);
      DESTABILIZER_INTERFERENCE_DRAW = var0.comment("Extra FE per tick each destabilizer burns while it is interfering with another.")
         .defineInRange("destabilizerInterferenceDraw", 180, 0, 1000000);
      DESTABILIZER_COLLAPSE_SECONDS = var0.comment(
            "How long (seconds) a destabilizer that lost an interference fight stays down before it can be switched on again."
         )
         .defineInRange("destabilizerCollapseSeconds", 60, 0, 3600);
      PROJECTOR_BROWNOUT_SECONDS = var0.comment(
            new String[]{
               "Seconds the open rift holds on after the power runs out, with alarms going, before it fails.",
               "Restore the power (or shut down with the breaker or emergency stop) inside this time and nothing happens. 0 = no warning."
            }
         )
         .defineInRange("powerLossWarningSeconds", 10, 0, 600);
      PROJECTOR_RUPTURE_CHANCE = var0.comment(
            new String[]{
               "Chance (0-1) that a rift left without power ruptures instead of collapsing safely: it explodes",
               "(entities only, no block damage) into a huge rip that nothing can close. 0 turns ruptures off."
            }
         )
         .defineInRange("powerLossRuptureChance", 0.5, 0.0, 1.0);
      PROJECTOR_RUPTURE_SECONDS = var0.comment(
            new String[]{
               "Seconds a ruptured rift stays in the world before it seals itself. The projector can't open a new rift",
               "(and the Rift Lance can't fire) until it has."
            }
         )
         .defineInRange("ruptureSeconds", 3600, 10, 86400);
      PROJECTOR_CASCADE_CHANCE = var0.comment(
            new String[]{
               "Chance (0-1) that a startup goes bad: a cascading failure sets in a while after the rift opens.",
               "It overloads the machine like an out-of-range target, the controls stop answering, and only pulling the",
               "Rift Breaker stops it. If it runs its course the blast always destroys a Resonance Coil."
            }
         )
         .defineInRange("cascadeChance", 0.05, 0.0, 1.0);
      PROJECTOR_CASCADE_DELAY = var0.comment("Seconds after startup before a cascading failure sets in.").defineInRange("cascadeDelaySeconds", 60, 1, 3600);
      PROJECTOR_FUEL_MULTIPLIER = var0.comment(
            new String[]{"Multiplies how much FE fuel items give (Arcane Essence 10k, Eye of Ender 5k, Ender Pearl 3k,", "Echo Shard 25k, Nether Star 500k)."}
         )
         .defineInRange("fuelMultiplier", 1.0, 0.0, 1000.0);
      KINETIC_FE_PER_RPM = var0.comment("Create: FE per tick the Kinetic Port makes for each RPM (256 RPM x 4 = 1,024 FE/t).")
         .defineInRange("kineticFePerRpm", 4.0, 0.0, 10000.0);
      KINETIC_STRESS_PER_RPM = var0.comment("Create: stress units the Kinetic Port draws per RPM. Needs a game restart to change.")
         .defineInRange("kineticStressPerRpm", 8.0, 0.0, 10000.0);
      var0.pop();
      var0.push("lance");
      LANCE_ENABLED = var0.comment("Allow the Rift Lance (a fire-control panel that seeks out a player and fires the projector through a tear at them).")
         .define("enabled", true);
      LANCE_ORBITAL = var0.comment(
            new String[]{
               "Orbital strikes: when the target stands under a sky rift held open by a Rift Spire, the far tear opens in",
               "the sky right above them and the Lance comes straight down out of it, instead of from a tear beside them."
            }
         )
         .define("orbitalStrikes", true);
      LANCE_DAMAGE = var0.comment("Damage of a Rift Lance shot. It ignores armour; a Totem of Undying still saves you.")
         .defineInRange("damage", 1000.0, 0.0, 100000.0);
      LANCE_SHOT_COST = var0.comment("FE a shot takes from the projector's battery.").defineInRange("shotCost", 250000, 0, 1000000000);
      LANCE_SEEK_COST = var0.comment("FE each seek sweep takes (four sweeps to lock on).").defineInRange("seekCost", 40000, 0, 1000000000);
      LANCE_COOLDOWN = var0.comment("Seconds the capacitors need to recharge after a shot.").defineInRange("cooldownSeconds", 15, 0, 3600);
      LANCE_LOCK_SECONDS = var0.comment("Seconds a lock holds before the target has to be found again (from the third sweep).")
         .defineInRange("lockSeconds", 30, 1, 3600);
      LANCE_HITS_PLAYERS = var0.comment(
            new String[]{
               "Whether the lance may target players at all. Server PvP being off always blocks it. Teammates can be targeted;",
               "what shelters a target is standing on a claim that isn't yours or your party's (see respectClaims)."
            }
         )
         .define("hitsPlayers", true);
      LANCE_HIDE_DEPTH = var0.comment("Blocks below the surface where a player can't be locked on to (the search stays blurred). 0 = no hiding.")
         .defineInRange("hideDepth", 20, 0, 512);
      LANCE_STOPPED_BY = var0.comment(
            new String[]{
               "The lance burns through blocks, except those at least this blast resistant: 1200 is obsidian, crying obsidian,",
               "reinforced deepslate, netherite and the like (bedrock always stops it). Lower it to let more blocks stop the lance,",
               "or set it very high to let it through everything but bedrock."
            }
         )
         .defineInRange("stoppedByBlastResistance", 1200.0, 0.0, 1.0E9);
      LANCE_PANEL_RANGE = var0.comment("How far (blocks) a Rift Lance panel can be from the Rift Projector it fires.").defineInRange("panelRange", 16, 4, 64);
      LANCE_HITS_CREATURES = var0.comment("List creatures in the loaded chunks round each online player as targets too (picked one at a time).")
         .define("hitsCreatures", true);
      LANCE_CREATURE_CHUNKS = var0.comment("How many chunks round each player to list creatures from (only chunks that are loaded and ticking).")
         .defineInRange("creatureChunkRadius", 2, 0, 8);
      // 1.0.0 (owner: "expand the target amount for the ALL on the lance"): the list was fixed at 12 round each player, 48 in all
      LANCE_CREATURES_PER_PLAYER = var0.comment(
            new String[]{
               "How many creatures round each player the Lance lists, nearest first. ALL fires a beam at every creature",
               "on the list, so this is also how many it can hit round one player in a single shot."
            }
         )
         .defineInRange("creaturesPerPlayer", 32, 1, 128);
      LANCE_CREATURES_LISTED = var0.comment("The most creatures the Lance lists in all, across every player. ALL never fires at more than this.")
         .defineInRange("creaturesListed", 96, 1, 256);
      LANCE_HITS_BOSSES = var0.comment("Whether bosses (the Wither, the Ender Dragon and modded bosses) can be targeted.").define("hitsBosses", false);
      var0.pop();
      var0.push("riftSpire");
      SPIRE_ENABLED = var0.comment("Whether the Rift Spire can tear the sky open at all.").define("enabled", true);
      SPIRE_CAPACITY = var0.comment("FE the Rift Spire stores. It must be full to start, and the start-up spends all of it.")
         .defineInRange("capacity", 4000000, 10000, 2000000000);
      SPIRE_MAX_INPUT = var0.comment("FE per tick the Rift Spire accepts.").defineInRange("maxInput", 50000, 1, 100000000);
      SPIRE_TAP = var0.comment("FE per tick an open sky rift pours back into the Spire, which its Power Ports hand out.")
         .defineInRange("powerTap", 20000, 0, 100000000);
      SPIRE_PORT_OUTPUT = var0.comment("FE per tick each Power Port in the Spire's ring pushes into whatever is next to it while the sky is open.")
         .defineInRange("portOutput", 10000, 0, 100000000);
      SPIRE_STARTUP_SECONDS = var0.comment("How long the Spire takes from switching on to the sky tearing open.").defineInRange("startupSeconds", 50, 10, 600);
      SPIRE_OVERLOADS = var0.comment(
            new String[]{
               "Whether an open Spire that nobody draws power from overloads. In an overload its controls lock",
               "and only the hidden override lever behind the panel on its plinth can shut it down in time."
            }
         )
         .define("overloads", true);
      SPIRE_OVERLOAD_AFTER = var0.comment(
            new String[]{
               "How long an open Spire can sit with its store full before it overloads. At 90: about two minutes with a full",
               "powerTap of power still being fed in and none drawn off, about twelve with nothing feeding it but the open sky.",
               "It scales with this. Drawing power off slows or reverses it; it only builds while someone is within 160 blocks."
            }
         )
         .defineInRange("overloadAfterSeconds", 90, 5, 36000);
      SPIRE_OVERLOAD_SECONDS = var0.comment("Seconds you have, once it overloads, to pull the override lever before the sky cracks.")
         .defineInRange("overloadSeconds", 60, 5, 600);
      var0.pop();
      var0.push("effects");
      LIGHTNING_EFFECTS = var0.comment("Harmless visual lightning strikes when rifts tear open and when you are spat out.").define("lightningEffects", false);
      ONE_SIDED_RIFTS = var0.comment(
            new String[]{
               "Rifts opened by players keep the angle they were opened at, like machine rifts, instead of turning to face",
               "whoever looks at them, so from the side they are a thin slit. Client side."
            }
         )
         .define("oneSidedRifts", false);
      HEAT_SHIMMER = var0.comment("Air ripples with heat beside beams while they burn. Turned off by itself with shader packs. Client side.")
         .define("heatShimmer", true);
      PULL_NEARBY = var0.comment("Rifts drag nearby dropped items and mobs toward them (they are never teleported).").define("pullNearbyEntities", true);
      BLOOM = var0.comment("With Veil installed: whether glowing things bloom. Turn off if it costs you frames. Client side.").define("bloom", true);
      IMPACT_FRAMES = var0.comment(
            new String[]{
               "Whether a Rift Lance strike flashes two black-and-white ink frames, comic-style, as it lands.",
               "Off by default: it is a bright full-screen flash. Client side."
            }
         )
         .define("impactFrames", false);
      SCREEN_LIGHT = var0.comment("Whether a nearby Rift Lance strike floods the screen with warm light and cools the sky while it burns. Client side.")
         .define("screenLight", true);
      SCREEN_SHAKE = var0.comment("How hard big rift effects shake the camera. 0 turns shaking off, 1 is normal, 2 is double. Client side.")
         .defineInRange("screenShake", 1.0, 0.0, 2.0);
      VEIL_LIGHTS = var0.comment(
            new String[]{
               "With Veil installed: whether the machines and rifts cast real light round them. This switches Veil's",
               "deferred lighting on, which changes how the game draws everything and can distort how rifts and beams look.",
               "Off by default. Client side."
            }
         )
         .define("veilLights", false);
      SKY_ATMOSPHERE = var0.comment(
            new String[]{
               "Whether an open sky rift changes the sky round it: night falling, stars by day, aurora, star streams,",
               "the storm and the dust drawn up. The tear itself is always drawn. Turn off if it costs you frames. Client side."
            }
         )
         .define("skyRiftAtmosphere", true);
      SKY_NIGHT_GLOW = var0.comment(
            new String[]{
               "How strongly an open sky rift lights the night round it (the violet sky, lit clouds, the halo and the light",
               "on the ground), in percent. 0 turns it off. Client side."
            }
         )
         .defineInRange("skyRiftNightGlow", 100, 0, 100);
      ADDON_CONTROLS = var0.comment(
            new String[]{
               "With Create Controlling or Create: Lights & Controls installed, whether the machines swap their own controls",
               "for those mods' consoles, switches and buttons, already wired to their Redstone Link channels."
            }
         )
         .define("addonControls", true);
      BEAM_DAMAGE = var0.comment(
            new String[]{
               "Whether the Rift Spire's and the Rift Destabilizer's beams burn. At the edge you feel the heat and it crackles;",
               "inside, it burns through armour and kills in about a second. Creative and spectator players are safe, and",
               "dropped items are pushed out, never destroyed. The Rift Generator's beam is always harmless."
            }
         )
         .define("beamDamage", true);
      BEAM_UNMAKING = var0.comment("Whether whatever dies in a beam comes apart into light and ash instead of falling over.").define("beamUnmaking", true);
      TEAR_WORLD = var0.comment("Whether an open sky rift changes the world under it at all (the settings below). Nothing it does breaks blocks.")
         .define("skyRiftWorldEffects", true);
      TEAR_GRAVITY = var0.comment("Under an open sky rift gravity is lighter: you fall slower and jump higher, and dropped items float.")
         .define("skyRiftLightGravity", true);
      TEAR_WIND = var0.comment(
            new String[]{
               "Under an open sky rift a wind blows in toward the line under it: it carries leaves, grass, dust and smoke,",
               "and nudges mobs and dropped items (never players). Animals get skittish, endermen gather and villagers hide."
            }
         )
         .define("skyRiftWind", true);
      TEAR_CRYSTALS = var0.comment(
            new String[]{"Rift crystals slowly grow on the ground under an open sky rift (mined for rift shards). They shatter", "a while after it closes."}
         )
         .define("skyRiftCrystals", true);
      TEAR_ARRIVALS = var0.comment(
            new String[]{"Now and then something comes through an open sky rift: endermites, or a cache from the far side that", "falls to the ground."}
         )
         .define("skyRiftArrivals", true);
      MACHINE_EFFECTS = var0.comment(
            new String[]{
               "How much of the machines' start-up and running effects to draw: 2 everything, 1 no sky spiral and no",
               "climbing light bands, 0 only the charge lights (no arcs, rings, bands or sky effects). Client side."
            }
         )
         .defineInRange("machineEffects", 2, 0, 2);
      SPIRE_EFFECTS = var0.comment(
            new String[]{
               "How much of the Rift Spire's effects to draw: 2 everything, 1 fewer fine details and lights further off",
               "(the brush discharge, loose beam strands, sparks and glowing seams), 0 only the essentials. Client side."
            }
         )
         .defineInRange("spireEffects", 2, 0, 2);
      var0.pop();
      // 3.3 (owner: "gates sound are loud and a little annoying")
      var0.push("sounds");
      GATE_VOLUME = var0.comment(
            "How loud the Rift Gates are: their working sounds and their hum. 0.5 is the default (half what it was before 3.3,",
            "and heard about half as far); 1 is the old loudness; 0 silences them."
         )
         .defineInRange("gateVolume", 0.5, 0.0, 2.0);
      var0.pop();
      // 3.0 release sweep: troubleshooting lines kept out of an ordinary log
      var0.push("debug");
      LOG_CONSOLE_ACTIVITY = var0.comment(
            "Write a line to the log each time a machine's console is placed, re-laid, stamped as a copy, or set back to match",
            "its machine. For troubleshooting; off keeps the log quiet."
         )
         .define("logConsoleActivity", false);
      var0.pop();
      SPEC = var0.build();
   }

   /** The Rift Gates' loudness (0.5 before the config has loaded). */
   public static float gateVolume() {
      try {
         return SPEC.isLoaded() ? GATE_VOLUME.get().floatValue() : 0.5F;
      } catch (RuntimeException e) {
         return 0.5F;
      }
   }

   /** Is console activity logged? (Safe before the config has loaded: then no.) */
   public static boolean logActivity() {
      try {
         return SPEC.isLoaded() && LOG_CONSOLE_ACTIVITY.get();
      } catch (RuntimeException e) {
         return false;
      }
   }
}
