package com.riftwalk.entity;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /riftwalk testlance (operators only, 2.100): fires a real Rift Lance strike at whatever you are looking at,
 * without a generator, so the strike and its effects can be checked anywhere. Aimed at a creature it kills it
 * like the real lance; aimed at a block it strikes that point. "/riftwalk testlance sky" (2.103) opens the tear
 * 26 blocks over the target instead, as an orbital strike out of a Spire's sky rift does.
 */
@EventBusSubscriber(modid = "riftwalk")
public final class LanceTest {
   private LanceTest() {
   }

   @SubscribeEvent
   static void onCommands(RegisterCommandsEvent event) {
      event.getDispatcher().register(Commands.literal("riftwalk")
         .then(Commands.literal("testlance").requires(s -> s.hasPermission(2)).executes(c -> fire(c, false))
            .then(Commands.literal("sky").executes(c -> fire(c, true))))
         .then(Commands.literal("testoverload").requires(s -> s.hasPermission(2))
            .executes(c -> overload(c, 10))
            .then(Commands.argument("seconds", com.mojang.brigadier.arguments.IntegerArgumentType.integer(2, 120))
               .executes(c -> overload(c, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "seconds"))))));
   }

   /** /riftwalk testoverload [seconds] (2.109): the nearest formed Destabilizer within 48 blocks goes into overload. */
   private static int overload(CommandContext<CommandSourceStack> ctx, int seconds) {
      ServerLevel level = ctx.getSource().getLevel();
      Vec3 at = ctx.getSource().getPosition();
      com.riftwalk.machine.RiftDestabilizerBlockEntity best = null;
      double bd = 48.0 * 48.0;
      net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(at);
      for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-48, -16, -48), c.offset(48, 16, 48))) {
         if (level.getBlockEntity(p) instanceof com.riftwalk.machine.RiftDestabilizerBlockEntity d && d.isFormed()) {
            double dd = p.distToCenterSqr(at);
            if (dd < bd) {
               bd = dd;
               best = d;
            }
         }
      }
      if (best == null) {
         ctx.getSource().sendFailure(Component.literal("No formed Destabilizer within 48 blocks."));
         return 0;
      }
      best.forceOverload(level, seconds * 20);
      ctx.getSource().sendSuccess(() -> Component.literal("Destabilizer overloading: " + seconds + " s to rupture. Use the VENT to stop it."), false);
      return 1;
   }

   private static int fire(CommandContext<CommandSourceStack> ctx, boolean sky) {
      ServerPlayer p = ctx.getSource().getPlayer();
      if (p == null) {
         ctx.getSource().sendFailure(Component.literal("Run this as a player."));
         return 0;
      }
      ServerLevel level = p.serverLevel();
      Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
      Vec3 far = eye.add(look.scale(48.0));
      HitResult block = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
      Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
      EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, p, eye, end, new AABB(eye, end).inflate(1.5), e -> e instanceof LivingEntity && e.isAlive() && e != p);
      Entity target = hit != null ? hit.getEntity() : null;
      Vec3 aim = target != null ? target.position().add(0.0, target.getBbHeight() * 0.6, 0.0) : end;
      // the tear opens beside and a little above you, so you watch the shot go past
      Vec3 side = look.cross(new Vec3(0, 1, 0));
      side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
      Vec3 at = eye.add(look.scale(3.0)).add(side.scale(2.2)).add(0.0, 1.4, 0.0);
      if (sky) {
         // the orbital strike: the tear opens high over the target and the lance comes straight down
         at = aim.add(0.0, 26.0, 0.0);
      }
      LanceTearEntity tear = LanceTearEntity.create(level, at, aim, true, p.getUUID(), target != null ? target.getUUID() : null, 1000.0F, 40);
      level.addFreshEntity(tear);
      ctx.getSource().sendSuccess(() -> Component.literal(target != null ? "Lance test: firing at " + target.getName().getString() + " in two seconds." : "Lance test: firing at that point in two seconds."), false);
      return 1;
   }
}
