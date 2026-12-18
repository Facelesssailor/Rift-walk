package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * 2.139: the time bubble a detonated Temporal Core leaves behind. It is ticked by the Rift Generator that made it (the
 * Generator saves when it began and when it ends, so it survives a reload; the per-entity state here does not, which
 * only means a frozen thing is released early).
 *
 * <p>Inside the bubble time comes apart, in a repeating twenty-second cycle:
 * <ul>
 * <li>FREEZE (8 s): mobs, dropped items, falling blocks and shots in flight hang where they are. Players are slowed,
 * not frozen.</li>
 * <li>RACE (8 s): crops, saplings and anything else that grows gets a burst of growth, young animals grow up, mobs and
 * players move fast.</li>
 * </ul>
 * All the while: a shot that reaches the bubble's wall hangs there until the bubble ends; cause and effect come out of
 * order (the puff and cry of a hit come first and the damage lands half a second later; thunder comes before its
 * lightning); and a player who dies inside is snapped back five seconds instead, up to three times.
 */
@EventBusSubscriber(modid = "riftwalk")
public final class TimeBubble {
   public static final float RADIUS = 128.0F;
   public static final int DURATION = 3600;
   public static final int CYCLE = 400, FREEZE_END = 160, RACE_START = 200, RACE_END = 360;
   private static final int REWINDS = 3;

   private record Snap(Vec3 pos, float health, float yaw, float pitch) {
   }

   private record Late(UUID who, DamageSource source, float amount, long at) {
   }

   private record Bolt(Vec3 at, long when) {
   }

   private static final class State {
      ServerLevel level;
      Vec3 centre;
      long seen;
      int phase = -1;
      float radius = RADIUS;
      boolean stopsGrowth;
      boolean wild;
      final Map<UUID, Vec3> held = new HashMap<>();
      final Map<UUID, Vec3> heldVel = new HashMap<>();
      final Map<UUID, Vec3[]> hung = new HashMap<>();
      final Map<UUID, ArrayDeque<Snap>> snaps = new HashMap<>();
      final Map<UUID, Integer> rewinds = new HashMap<>();
      final List<Late> late = new ArrayList<>();
      final List<Bolt> bolts = new ArrayList<>();
   }

   private static final Map<Long, State> ACTIVE = new HashMap<>();
   private static boolean applyingLate;

   private TimeBubble() {
   }

   /** 0 freeze, 1 race, 2 calm, for a bubble of the given age in ticks. */
   public static int phase(long age) {
      int c = (int)Math.floorMod(age, (long)CYCLE);
      return c < FREEZE_END ? 0 : (c >= RACE_START && c < RACE_END ? 1 : 2);
   }

   /**
    * 2.149 (review B9): inside an uncontrolled bubble (a detonated core's, or a failed Loom's) machines write nothing
    * above the hotbar. The owner's rule is "nothing at all after a detonation"; a knocked-out Loom and the wrecked
    * Generator were still announcing themselves. Every machine's broadcast line asks here first.
    */
   public static boolean quiet(Level lv, BlockPos pos) {
      long now = lv.getGameTime();
      for (State s : ACTIVE.values()) {
         if (s.wild && s.level == lv && now - s.seen <= 40L && s.centre.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= (double)s.radius * s.radius) {
            return true;
         }
      }
      return false;
   }

   public static void forgetAll() {
      ACTIVE.clear();
   }

   /** A line above the hotbar, unless the player stands in an uncontrolled bubble (see quiet). Every machine line goes through here. */
   // 0.3.7.9 (owner's video: a Generator message ran off both edges of the screen): the action bar is one line and
   // cannot wrap. A message longer than BAR_MAX is shown in parts, one after the other; a newer message drops what is
   // left of an older one.
   private static final int BAR_MAX = 64, BAR_GAP = 45;
   private record BarRest(List<Component> parts, long at) {
   }
   private static final Map<UUID, BarRest> BAR_REST = new HashMap<>();
   private static final Map<UUID, String[]> BAR_LAST = new HashMap<>();

   static List<String> barParts(String s) {
      List<String> out = new ArrayList<>();
      s = s.trim();
      while (s.length() > BAR_MAX) {
         int cut = -1;
         for (String stop : new String[]{". ", "; ", ": ", ", ", " "}) {
            int i = s.lastIndexOf(stop, BAR_MAX - 1);
            if (i >= BAR_MAX / 3) {
               cut = i + stop.length() - 1;
               break;
            }
         }
         if (cut < 0) {
            cut = BAR_MAX;
         }
         out.add(s.substring(0, cut).trim());
         s = s.substring(cut).trim();
      }
      if (!s.isEmpty()) {
         out.add(s);
      }
      return out;
   }

   public static void bar(Player p, Component c) {
      if (p != null && !quiet(p.level(), p.blockPosition())) {
         if (p instanceof ServerPlayer sp) {
            String s = c.getString();
            long now = sp.serverLevel().getGameTime();
            String[] last = BAR_LAST.get(sp.getUUID());
            if (last != null && last[0].equals(s) && now < Long.parseLong(last[1])) {
               return;          // the same long message again while its parts are still being shown: it carries on
            }
            BAR_LAST.remove(sp.getUUID());
            BAR_REST.remove(sp.getUUID());
            if (s.length() > BAR_MAX) {
               List<String> parts = barParts(s);
               BAR_LAST.put(sp.getUUID(), new String[]{s, Long.toString(now + (long)parts.size() * BAR_GAP)});
               List<Component> rest = new ArrayList<>();
               for (int i = 1; i < parts.size(); i++) {
                  rest.add(Component.literal("\u2026 " + parts.get(i) + (i < parts.size() - 1 ? " \u2026" : "")).withStyle(c.getStyle()));
               }
               sp.displayClientMessage(Component.literal(parts.get(0) + " \u2026").withStyle(c.getStyle()), true);
               BAR_REST.put(sp.getUUID(), new BarRest(rest, now + BAR_GAP));
               return;
            }
         }
         p.displayClientMessage(c, true);
      }
   }

   @SubscribeEvent
   public static void onBarTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post ev) {
      if (BAR_REST.isEmpty()) {
         return;
      }
      for (Iterator<Map.Entry<UUID, BarRest>> it = BAR_REST.entrySet().iterator(); it.hasNext(); ) {
         Map.Entry<UUID, BarRest> e = it.next();
         ServerPlayer sp = ev.getServer().getPlayerList().getPlayer(e.getKey());
         if (sp == null || e.getValue().parts().isEmpty()) {
            it.remove();
         } else if (sp.serverLevel().getGameTime() >= e.getValue().at()) {
            List<Component> parts = new ArrayList<>(e.getValue().parts());
            sp.displayClientMessage(parts.remove(0), true);
            if (parts.isEmpty()) {
               it.remove();
            } else {
               e.setValue(new BarRest(parts, sp.serverLevel().getGameTime() + BAR_GAP));
            }
         }
      }
   }

   public static void bar(Player p, Component c, boolean overlay) {
      if (!overlay) {
         p.displayClientMessage(c, false);
      } else {
         bar(p, c);
      }
   }

   private static State find(Entity e) {
      if (!(e.level() instanceof ServerLevel lv)) {
         return null;
      }
      long now = lv.getGameTime();
      for (State s : ACTIVE.values()) {
         if (s.level == lv && now - s.seen <= 2L && e.position().distanceToSqr(s.centre) <= s.radius * s.radius) {
            return s;
         }
      }
      return null;
   }

   /** One tick of a core's bubble. Called by the Generator every server tick while its bubble lasts. */
   public static void tick(ServerLevel lv, BlockPos key, Vec3 c, long startedAt) {
      field(lv, key, c, RADIUS, phase(lv.getGameTime() - startedAt), java.util.Set.of(), false, true);
   }

   public static final int STOP = 0, RACE = 1, CALM = 2, SLOW = 3;

   /**
    * 2.142: one tick of any time field (a core's bubble, or a Chrono Loom's field).
    * phase: STOP, RACE, CALM (nothing but the standing effects) or SLOW. allow: players the field leaves alone.
    * freezePlayers: in STOP, players not on the allow list are held like everything else (else they are only slowed).
    * wild: the uncontrolled extras of a core's bubble (thunder before lightning).
    */
   public static void field(ServerLevel lv, BlockPos key, Vec3 c, float RADIUS, int phase, java.util.Set<UUID> allow, boolean freezePlayers, boolean wild) {
      long now = lv.getGameTime();
      State s = ACTIVE.computeIfAbsent(key.asLong(), k -> new State());
      s.level = lv;
      s.centre = c;
      s.seen = now;
      s.wild = wild;

      s.radius = RADIUS;
      s.stopsGrowth = phase == STOP || phase == SLOW;
      double r2 = RADIUS * RADIUS;
      List<Entity> all = lv.getEntities((Entity)null, new AABB(c, c).inflate(RADIUS + 4.0), e -> e.isAlive() && e.position().distanceToSqr(c) <= (RADIUS + 3.0) * (RADIUS + 3.0));
      if (phase != s.phase) {
         if (s.phase == 0) {
            release(lv, s);
         }
         s.phase = phase;
         // 2.146: nothing is written above the hotbar after a detonation (the owner asked for none); the sounds stay
         for (Entity e : all) {
            if (e instanceof ServerPlayer p && p.position().distanceToSqr(c) <= r2) {
               p.playNotifySound(phase == 0 ? SoundEvents.BEACON_DEACTIVATE : (phase == 1 ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.AMETHYST_BLOCK_CHIME), SoundSource.AMBIENT, 0.7F, phase == 0 ? 0.5F : 1.6F);
            }
         }
      }

      for (Entity e : all) {
         double d2 = e.position().distanceToSqr(c);
         boolean inside = d2 <= r2;
         // a shot that reaches the wall hangs there until the bubble ends
         if (e instanceof Projectile && !s.hung.containsKey(e.getUUID()) && e.getDeltaMovement().lengthSqr() > 0.01) {
            double d = Math.sqrt(d2);
            if (d >= RADIUS - 2.5 && d <= RADIUS + 2.5) {
               s.hung.put(e.getUUID(), new Vec3[]{e.position(), e.getDeltaMovement()});
               lv.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY(), e.getZ(), 6, 0.1, 0.1, 0.1, 0.01);
               lv.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.AMBIENT, 1.0F, 0.6F);
            }
         }
         if (!inside || s.hung.containsKey(e.getUUID())) {
            continue;
         }
         if (e instanceof ServerPlayer p) {
            if (p.isSpectator()) {
               continue;
            }
            if (now % 20L == 0L) {
               ArrayDeque<Snap> q = s.snaps.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
               q.addLast(new Snap(p.position(), p.getHealth(), p.getYRot(), p.getXRot()));
               while (q.size() > 6) {
                  q.removeFirst();
               }
            }
            if (allow.contains(p.getUUID())) {
               continue;
            }
            // 2.153: a ward with TIME on keeps the field off whoever stands inside it, and carries the load of doing so
            if (phase != CALM && Wards.blocks(lv, e.position(), Wards.TIME, 0.0006F)) {
               continue;
            }
            // 2.151: creative players too. The owner, testing in creative and taken off the list, was not held
            if (phase == 0 && freezePlayers) {
               // held like everything else: pinned where they stood when the stop took them
               Vec3 at = s.held.computeIfAbsent(p.getUUID(), k -> p.position());
               if (p.position().distanceToSqr(at) > 0.09) {
                  p.connection.teleport(at.x, at.y, at.z, p.getYRot(), p.getXRot());
               }
               p.setDeltaMovement(Vec3.ZERO);
               p.fallDistance = 0.0F;
               p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 10, true, false, false));
               p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 30, 10, true, false, false));
               p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 10, true, false, false));
               p.addEffect(new MobEffectInstance(MobEffects.JUMP, 30, 128, true, false, false));
            } else if (phase == 0) {
               p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, true, false, false));
            } else if (phase == SLOW) {
               p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, true, false, false));
               p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 30, 1, true, false, false));
            } else if (phase == 1) {
               p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 1, true, false, false));
               p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 30, 1, true, false, false));
            }
            continue;
         }
         // 2.153: the same for everything else the field would hold, slow or hurry (and only those: a wall of item frames loads nothing)
         if (phase != CALM && (e instanceof LivingEntity || e instanceof Projectile || e instanceof ItemEntity || e instanceof FallingBlockEntity)
            && Wards.blocks(lv, e.position(), Wards.TIME, 0.0006F)) {
            continue;
         }
         if (phase == 0) {
            boolean thing = e instanceof Projectile || e instanceof ItemEntity || e instanceof FallingBlockEntity;
            if (e instanceof LivingEntity || thing) {
               if (!s.held.containsKey(e.getUUID())) {
                  s.held.put(e.getUUID(), e.position());
                  if (thing) {
                     s.heldVel.put(e.getUUID(), e.getDeltaMovement());
                  }
               }
               Vec3 at = s.held.get(e.getUUID());
               e.setPos(at.x, at.y, at.z);
               e.setDeltaMovement(Vec3.ZERO);
               e.hasImpulse = true;
               e.fallDistance = 0.0F;
               if (e instanceof LivingEntity le) {
                  le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 10, true, false, false));
                  le.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20, 10, true, false, false));
                  if (le instanceof Mob m) {
                     m.getNavigation().stop();
                  }
               }
            }
         } else if (phase == SLOW) {
            if (e instanceof LivingEntity le) {
               le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, true, false, false));
               le.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 20, 2, true, false, false));
            } else if (e instanceof Projectile || e instanceof ItemEntity || e instanceof FallingBlockEntity) {
               // things in flight crawl: most of their speed is taken back every tick
               Vec3 v = e.getDeltaMovement();
               if (v.lengthSqr() > 0.0004) {
                  e.setPos(e.getX() - v.x * 0.7, e.getY() - v.y * 0.7, e.getZ() - v.z * 0.7);
               }
            }
         } else if (phase == 1) {
            if (e instanceof AgeableMob am && am.getAge() < 0) {
               am.setAge(Math.min(0, am.getAge() + 60));
            }
            if (e instanceof LivingEntity le) {
               le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20, 2, true, false, false));
            }
         }
      }

      // shots held at the wall
      for (Iterator<Map.Entry<UUID, Vec3[]>> it = s.hung.entrySet().iterator(); it.hasNext(); ) {
         Map.Entry<UUID, Vec3[]> en = it.next();
         Entity e = lv.getEntity(en.getKey());
         if (e == null || !e.isAlive()) {
            it.remove();
            continue;
         }
         Vec3 at = en.getValue()[0];
         e.setPos(at.x, at.y, at.z);
         e.setDeltaMovement(Vec3.ZERO);
         e.hasImpulse = true;
      }

      RandomSource rnd = lv.random;
      if (phase == 1) {
         // growth: a burst of random ticks on the surface all through the bubble
         BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
         for (int i = 0; i < 400; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2.0, rad = Math.sqrt(rnd.nextDouble()) * RADIUS;
            int x = (int)Math.floor(c.x + Math.cos(ang) * rad), z = (int)Math.floor(c.z + Math.sin(ang) * rad);
            at.set(x, 0, z);
            if (!lv.isLoaded(at)) {
               continue;
            }
            int top = lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            at.set(x, top - 1 - rnd.nextInt(2), z);
            BlockState st = lv.getBlockState(at);
            if (st.isRandomlyTicking()) {
               st.randomTick(lv, at.immutable(), rnd);
            }
         }
      }

      // thunder first, then the lightning it belongs to
      if (wild && rnd.nextInt(70) == 0) {
         double ang = rnd.nextDouble() * Math.PI * 2.0, rad = Math.sqrt(rnd.nextDouble()) * RADIUS * 0.8;
         int x = (int)Math.floor(c.x + Math.cos(ang) * rad), z = (int)Math.floor(c.z + Math.sin(ang) * rad);
         if (lv.isLoaded(new BlockPos(x, 0, z))) {
            Vec3 p = new Vec3(x + 0.5, lv.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5);
            lv.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 6.0F, 0.7F);
            s.bolts.add(new Bolt(p, now + 35L));
         }
      }
      for (Iterator<Bolt> it = s.bolts.iterator(); it.hasNext(); ) {
         Bolt b = it.next();
         if (now >= b.when) {
            it.remove();
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(lv);
            if (bolt != null) {
               bolt.moveTo(b.at);
               bolt.setVisualOnly(true);
               lv.addFreshEntity(bolt);
            }
         }
      }

      // the damage of hits whose puff and cry already happened
      if (!s.late.isEmpty()) {
         List<Late> due = new ArrayList<>();
         for (Iterator<Late> it = s.late.iterator(); it.hasNext(); ) {
            Late l = it.next();
            if (now >= l.at) {
               it.remove();
               due.add(l);
            }
         }
         applyingLate = true;
         try {
            for (Late l : due) {
               if (lv.getEntity(l.who) instanceof LivingEntity le && le.isAlive()) {
                  le.invulnerableTime = 0;
                  le.hurt(l.source, l.amount);
               }
            }
         } finally {
            applyingLate = false;
         }
      }
   }

   private static void release(ServerLevel lv, State s) {
      for (Map.Entry<UUID, Vec3> en : s.heldVel.entrySet()) {
         Entity e = lv.getEntity(en.getKey());
         if (e != null && e.isAlive()) {
            e.setDeltaMovement(en.getValue());
            e.hasImpulse = true;
         }
      }
      s.held.clear();
      s.heldVel.clear();
   }

   /** The bubble is over: everything held goes on its way. */
   public static void end(ServerLevel lv, BlockPos key) {
      State s = ACTIVE.remove(key.asLong());
      if (s == null) {
         return;
      }
      release(lv, s);
      for (Map.Entry<UUID, Vec3[]> en : s.hung.entrySet()) {
         Entity e = lv.getEntity(en.getKey());
         if (e != null && e.isAlive()) {
            e.setDeltaMovement(en.getValue()[1]);
            e.hasImpulse = true;
         }
      }
      applyingLate = true;
      try {
         for (Late l : s.late) {
            if (lv.getEntity(l.who) instanceof LivingEntity le && le.isAlive()) {
               le.hurt(l.source, l.amount);
            }
         }
      } finally {
         applyingLate = false;
      }
      for (ServerPlayer p : lv.players()) {
         if (p.position().distanceToSqr(s.centre) <= (s.radius + 16.0) * (s.radius + 16.0)) {
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 1.0F, 0.6F);
         }
      }
   }

   /**
    * 2.142: a Loom's field has failed. Everything it was holding lurches forward: shots fly on at twice their speed,
    * and every creature inside moves fast for ten seconds.
    */
   public static void snapBack(ServerLevel lv, BlockPos key) {
      State s = ACTIVE.get(key.asLong());
      if (s == null) {
         return;
      }
      for (Map.Entry<UUID, Vec3> en : s.heldVel.entrySet()) {
         en.setValue(en.getValue().scale(2.0));
      }
      for (Map.Entry<UUID, Vec3[]> en : s.hung.entrySet()) {
         en.getValue()[1] = en.getValue()[1].scale(2.0);
      }
      for (Entity e : lv.getEntities((Entity)null, new AABB(s.centre, s.centre).inflate(s.radius), x -> x instanceof LivingEntity && x.position().distanceToSqr(s.centre) <= s.radius * s.radius)) {
         ((LivingEntity)e).addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 3, true, false, false));
         if (e instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("ui.riftwalk.loom.snapback"), true);
         }
      }
      end(lv, key);
   }

   /** 2.142: nothing grows where time is stopped or slowed. */
   @SubscribeEvent
   public static void onGrow(net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre ev) {
      if (!(ev.getLevel() instanceof ServerLevel lv)) {
         return;
      }
      long now = lv.getGameTime();
      Vec3 p = Vec3.atCenterOf(ev.getPos());
      for (State s : ACTIVE.values()) {
         if (s.level == lv && s.stopsGrowth && now - s.seen <= 2L && p.distanceToSqr(s.centre) <= s.radius * s.radius) {
            ev.setResult(net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre.Result.DO_NOT_GROW);
            return;
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public static void onHurt(LivingIncomingDamageEvent ev) {
      LivingEntity le = ev.getEntity();
      if (applyingLate || le instanceof Player || ev.getAmount() <= 0.0F || le.level().isClientSide) {
         return;
      }
      State s = find(le);
      if (s == null) {
         return;
      }
      ServerLevel lv = s.level;
      // effect before cause: the puff and the cry now, the damage half a second on
      lv.sendParticles(ParticleTypes.DAMAGE_INDICATOR, le.getX(), le.getY(0.6), le.getZ(), 6, 0.2, 0.2, 0.2, 0.1);
      lv.sendParticles(ParticleTypes.POOF, le.getX(), le.getY(0.5), le.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
      lv.playSound(null, le.getX(), le.getY(), le.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 0.8F, 0.6F);
      s.late.add(new Late(le.getUUID(), ev.getSource(), ev.getAmount(), lv.getGameTime() + 12L));
      ev.setCanceled(true);
   }

   @SubscribeEvent(priority = EventPriority.HIGH)
   public static void onDeath(LivingDeathEvent ev) {
      if (!(ev.getEntity() instanceof ServerPlayer p)) {
         return;
      }
      State s = find(p);
      if (s == null) {
         return;
      }
      int used = s.rewinds.getOrDefault(p.getUUID(), 0);
      ArrayDeque<Snap> q = s.snaps.get(p.getUUID());
      if (used >= REWINDS || q == null || q.isEmpty()) {
         return;
      }
      Snap back = q.peekFirst();
      q.clear();
      s.rewinds.put(p.getUUID(), used + 1);
      ev.setCanceled(true);
      ServerLevel lv = s.level;
      lv.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY(1.0), p.getZ(), 60, 0.4, 0.8, 0.4, 0.2);
      p.setHealth(Math.max(back.health, 8.0F));
      p.clearFire();
      p.fallDistance = 0.0F;
      p.setDeltaMovement(Vec3.ZERO);
      p.teleportTo(lv, back.pos.x, back.pos.y, back.pos.z, back.yaw, back.pitch);
      p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, true, false, false));
      p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, false));
      lv.sendParticles(ParticleTypes.REVERSE_PORTAL, back.pos.x, back.pos.y + 1.0, back.pos.z, 60, 0.4, 0.8, 0.4, 0.2);
      lv.playSound(null, back.pos.x, back.pos.y, back.pos.z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 0.5F);
   }

   /** Putting the core in, and taking it out again, by hand at the open machine. */
   @SubscribeEvent
   public static void onUse(PlayerInteractEvent.RightClickBlock ev) {
      if (ev.getLevel().isClientSide || ev.getHand() != InteractionHand.MAIN_HAND || !(ev.getEntity() instanceof ServerPlayer p)) {
         return;
      }
      ItemStack held = p.getMainHandItem();
      boolean core = held.is(ModBlocks.TEMPORAL_CORE.get());
      if (!core && !(held.isEmpty() && p.isShiftKeyDown())) {
         return;
      }
      BlockPos ctl = RiftProjectorMultiblock.findController(ev.getLevel(), ev.getPos());
      if (ctl == null || !(ev.getLevel().getBlockEntity(ctl) instanceof RiftProjectorBlockEntity gen)) {
         return;
      }
      if (core) {
         if (gen.insertCore(p)) {
            if (!p.getAbilities().instabuild) {
               held.shrink(1);
            }
         }
         ev.setCanceled(true);
         ev.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
      } else if (gen.hasCore() && gen.bayOpen()) {
         if (gen.removeCore(p)) {
            ItemStack out = new ItemStack(ModBlocks.TEMPORAL_CORE.get());
            if (!p.getInventory().add(out)) {
               p.drop(out, false);
            }
            ev.setCanceled(true);
            ev.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
         }
      }
   }
}
