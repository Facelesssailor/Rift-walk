package com.riftwalk.machine;

import com.riftwalk.compat.create.CreateHook;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class RiftBuilderItem extends Item {
   private static final TagKey<Block> FLOOR = BlockTags.create(RiftWalkMod.id("machine_floor"));

   public RiftBuilderItem(Properties var1) {
      super(var1);
   }

   private static RiftBuilderItem.Machine mode(ItemStack var0) {
      CompoundTag var1 = ((CustomData)var0.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)).copyTag();
      int var2 = var1.getInt("Machine");
      RiftBuilderItem.Machine[] var3 = RiftBuilderItem.Machine.values();
      return var3[Math.floorMod(var2, var3.length)];
   }

   private static void setMode(ItemStack var0, RiftBuilderItem.Machine var1) {
      CustomData.update(DataComponents.CUSTOM_DATA, var0, var1x -> var1x.putInt("Machine", var1.ordinal()));
   }

   public InteractionResultHolder<ItemStack> use(Level var1, Player var2, InteractionHand var3) {
      ItemStack var4 = var2.getItemInHand(var3);
      if (!var2.isShiftKeyDown()) {
         return InteractionResultHolder.pass(var4);
      }

      RiftBuilderItem.Machine var5 = RiftBuilderItem.Machine.values()[(mode(var4).ordinal() + 1) % RiftBuilderItem.Machine.values().length];
      setMode(var4, var5);
      if (!var1.isClientSide) {
         var2.displayClientMessage(
            Component.translatable("item.riftwalk.rift_builder.mode", new Object[]{var5.label()}).withStyle(ChatFormatting.LIGHT_PURPLE), true
         );
      }

      var1.playSound(var2, var2.blockPosition(), (SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
      return InteractionResultHolder.sidedSuccess(var4, var1.isClientSide);
   }

   public InteractionResult useOn(UseOnContext var1) {
      Player var2 = var1.getPlayer();
      if (var2 == null) {
         return InteractionResult.PASS;
      }

      if (var2.isShiftKeyDown()) {
         this.use(var1.getLevel(), var2, var1.getHand());
         return InteractionResult.sidedSuccess(var1.getLevel().isClientSide);
      }

      if (!var2.getAbilities().instabuild) {
         if (!var1.getLevel().isClientSide) {
            var2.displayClientMessage(Component.translatable("item.riftwalk.rift_builder.creative").withStyle(ChatFormatting.RED), true);
         }

         return InteractionResult.FAIL;
      } else if (!(var1.getLevel() instanceof ServerLevel var3)) {
         return InteractionResult.SUCCESS;
      } else {
         BlockPos var13 = var1.getClickedPos().relative(var1.getClickedFace());
         Direction var5 = var2.getDirection();
         RiftBuilderItem.Machine var6 = mode(var1.getItemInHand());
         if ((var6 == RiftBuilderItem.Machine.GATE || var6 == RiftBuilderItem.Machine.GATE_LARGE) && CreateHook.isTrack(var3.getBlockState(var1.getClickedPos()))) {
            // 2.165 (owner: the gate keeps a track under it): used on a straight train track, the gate stands over it:
            // its platform flush with the ground the track lies on, the track through the middle of its opening
            Direction trackFacing = CreateHook.trackFacing(var3.getBlockState(var1.getClickedPos()), var5);
            if (trackFacing != null) {
               var13 = var1.getClickedPos().below();
               var5 = trackFacing;
            }
         }
         int[] var7 = new int[]{0, 0};
         BlockPos var8 = var13.above();
         clearSpace(var3, var6, var8, var5);
         switch (var6) {
            case SPIRE:
               ArrayList var14 = new ArrayList();
               int var15 = 6;

               for (int var16 = -var15; var16 <= var15; var16++) {
                  for (int var12 = -var15; var12 <= var15; var12++) {
                     var14.add(var13.offset(var16, 0, var12));
                  }
               }

               lay(var3, var14, var13.relative(var5.getOpposite(), var15), var7);
               put(
                  var3,
                  var8,
                  (BlockState)((RiftSpireBlock)ModBlocks.RIFT_SPIRE.get()).defaultBlockState().setValue(RiftSpireBlock.FACING, var5.getOpposite()),
                  var2,
                  var1.getItemInHand(),
                  var7
               );
               break;
            case FIELD:
               ArrayList var9 = new ArrayList();

               for (int var10 = -2; var10 <= 2; var10++) {
                  for (int var11 = -2; var11 <= 2; var11++) {
                     var9.add(var13.offset(var10, 0, var11));
                  }
               }

               lay(var3, var9, var13.relative(var5.getOpposite(), 2), var7);
               put(
                  var3,
                  var8,
                  (BlockState)((RiftDestabilizerBlock)ModBlocks.RIFT_DESTABILIZER.get())
                     .defaultBlockState()
                     .setValue(RiftDestabilizerBlock.FACING, var5.getOpposite()),
                  var2,
                  var1.getItemInHand(),
                  var7
               );
               break;
            case GENERATOR:
               lay(var3, RiftProjectorMultiblock.platform(var8, var5), RiftProjectorMultiblock.at(var8, var5, -4, -1, -6), var7);
               put(
                  var3,
                  var8,
                  (BlockState)((RiftProjectorBlock)ModBlocks.RIFT_PROJECTOR.get()).defaultBlockState().setValue(RiftProjectorBlock.FACING, var5),
                  var2,
                  var1.getItemInHand(),
                  var7
               );
               break;
            case LOOM:
               // 2.147: the full-size Chrono Loom: a 13 x 13 Rift Frame platform with a Rift Power Port in the middle of
               // the far edge, the Loom in the centre, its two consoles on the builder's edge, the builder on its allow list.
               // It needs 28 blocks of clear height
               ArrayList loomFloor = new ArrayList();

               for (int dx = -6; dx <= 6; dx++) {
                  for (int dz = -6; dz <= 6; dz++) {
                     loomFloor.add(var13.offset(dx, 0, dz));
                  }
               }

               lay(var3, loomFloor, var13.relative(var5, 6), var7);
               put(var3, var8, ModBlocks.CHRONO_LOOM.get().defaultBlockState(), var2, var1.getItemInHand(), var7);
               if (var3.getBlockEntity(var8) instanceof RiftLoomBlockEntity loom && var2 instanceof net.minecraft.server.level.ServerPlayer sp) {
                  loom.allow(sp.getUUID(), sp.getGameProfile().getName(), true);
                  loom.placeConsoles(var3, var5.getOpposite());
               }
               break;
            case COURIER:
               // 2.150: the Courier launch tube: a 7 x 7 Rift Frame platform with a Rift Power Port in the middle of the
               // far edge, the bay in the centre, its desk and two consoles on the builder's side. 14 blocks of clear height
               ArrayList bayFloor = new ArrayList();

               for (int dx = -3; dx <= 3; dx++) {
                  for (int dz = -3; dz <= 3; dz++) {
                     bayFloor.add(var13.offset(dx, 0, dz));
                  }
               }

               lay(var3, bayFloor, var13.relative(var5, 3), var7);
               put(var3, var8, ModBlocks.RIFT_COURIER.get().defaultBlockState(), var2, var1.getItemInHand(), var7);
               if (var3.getBlockEntity(var8) instanceof RiftCourierBlockEntity bay) {
                  bay.enrol(var3);
                  bay.placeConsole(var3, var5.getOpposite());
                  if (bay.spire() == null) {
                     var3.playSound(null, var13, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8F, 0.7F);
                     var2.displayClientMessage(Component.translatable("ui.riftwalk.courier.no_spire").withStyle(ChatFormatting.GOLD), true);
                     return InteractionResult.CONSUME;
                  }
               }
               break;
            case GATE:
            case GATE_LARGE:
               // 2.161: the Rift Gate: a 15 x 7 Rift Frame platform (15 along the gate's plane, 7 through it) with the
               // gate's controller as its centre block, in the floor, and a Rift Power Port in the middle of the back
               // edge. The gate's front looks the way the builder faces; its desk and two consoles stand at the far
               // edge, on the builder's right. 14 blocks of clear height
               // 2.166: or the supersized gate: 27 x 13, 26 high, the same in every other way
               var8 = var13;
               GateShape gsh = GateShape.of(var6 == RiftBuilderItem.Machine.GATE_LARGE);
               ArrayList gateFloor = new ArrayList();

               for (int ga = -gsh.halfAlong; ga <= gsh.halfAlong; ga++) {
                  for (int gd = -gsh.halfDeep; gd <= gsh.halfDeep; gd++) {
                     if (ga != 0 || gd != 0) {
                        gateFloor.add(var13.offset(GateShape.turn(ga, 0, gd, var5)));
                     }
                  }
               }

               // (review 2.161 B3) the desk stands in the platform's front row, so its operator stands just off the
               // platform: a three-block step of Rift Frame is laid there, level with the deck, with headroom cleared
               for (int ga = -gsh.halfAlong; ga <= -gsh.halfAlong + 2; ga++) {
                  BlockPos gateStep = var13.offset(GateShape.turn(ga, 0, gsh.halfDeep + 1, var5));
                  gateFloor.add(gateStep);
                  for (int gy = 1; gy <= 3; gy++) {
                     clear(var3, gateStep.above(gy), var13);
                  }
               }
               lay(var3, gateFloor, var13.offset(GateShape.turn(0, 0, -gsh.halfDeep, var5)), var7);
               Block gateBlock = gsh.large ? ModBlocks.RIFT_GATE_LARGE.get() : ModBlocks.RIFT_GATE.get();
               if (!var3.getBlockState(var13).is(gateBlock) && !var3.isEmptyBlock(var13)) {
                  var3.removeBlockEntity(var13);
               }
               put(var3, var13, gateBlock.defaultBlockState().setValue(RiftGateBlock.FACING, var5), var2, var1.getItemInHand(), var7);
               break;
            case CONTROL_ROOM: {
               // 3.2 (owner: "control room should be a dedicated structure that can expand as more machines link to it"):
               // the room in front of the builder, the Control Room Core inside.
               // It builds only into air, plants and natural ground, and says what is in the way
               // 3.4: the tiered room: its vestibule's outer door two blocks ahead, the core on the platform inside
               BlockPos corePos = var13.relative(var5.getClockWise(), 1).relative(var5, 9);
               if (!ControlRoomCoreBlockEntity.clearable(var3.getBlockState(corePos))) {
                  var2.displayClientMessage(Component.translatable("ui.riftwalk.room.blocked", var3.getBlockState(corePos).getBlock().getName(),
                     corePos.getX() + " " + corePos.getY() + " " + corePos.getZ()), true);
                  return InteractionResult.FAIL;
               }
               var3.setBlock(corePos, ModBlocks.CONTROL_ROOM_CORE.get().defaultBlockState(), 3);
               if (!(var3.getBlockEntity(corePos) instanceof ControlRoomCoreBlockEntity core)) {
                  return InteractionResult.FAIL;
               }
               BlockPos in = core.buildEntrance(var3, var5);
               if (in != null) {
                  var3.setBlock(corePos, Blocks.AIR.defaultBlockState(), 3);
                  var2.displayClientMessage(Component.translatable("ui.riftwalk.room.blocked", var3.getBlockState(in).getBlock().getName(),
                     in.getX() + " " + in.getY() + " " + in.getZ()), true);
                  return InteractionResult.FAIL;
               }
               var3.playSound(null, corePos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8F, 0.7F);
               var2.displayClientMessage(Component.translatable("item.riftwalk.rift_builder.control_room_built").withStyle(ChatFormatting.AQUA), true);
               return InteractionResult.CONSUME;
            }
            case WARD:
               // 2.155: a ward. No platform: the Ward Console stands where you clicked, facing the way you face, with a
               // Rift Power Port in the ground under it; four Ward Pylons on the corners of a 16-block square that
               // reaches 4 blocks behind the console and 12 in front, each set on the ground it finds there.
               var8 = var13;
               if (!var3.getBlockState(var13.below()).is(ModBlocks.RIFT_POWER_PORT.get())) {
                  if (ModBlocks.isGate(var3.getBlockState(var13.below()))) {
                     var3.setBlock(var13.below(), Blocks.AIR.defaultBlockState(), 3); // (review 2.161 B1)
                  }
                  var3.removeBlockEntity(var13.below());
                  var3.setBlock(var13.below(), ModBlocks.RIFT_POWER_PORT.get().defaultBlockState(), 3);
                  var7[0]++;
               }
               for (int dy = 0; dy <= 2; dy++) {
                  clear(var3, var13.above(dy), var13.below());
                  clear(var3, var13.relative(var5.getClockWise()).above(dy), var13.below());
               }
               put(var3, var13, ModBlocks.WARD_CONSOLE.get().defaultBlockState(), var2, var1.getItemInHand(), var7);
               BlockPos ringMid = var13.relative(var5, 4);
               for (int sx = -1; sx <= 1; sx += 2) {
                  for (int sz = -1; sz <= 1; sz += 2) {
                     BlockPos foot = groundAt(var3, ringMid.offset(sx * 8, 0, sz * 8));
                     if (foot == null) {
                        var7[1]++;
                        continue;
                     }
                     for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                           for (int dy = 0; dy < WardPylonBlock.HEIGHT; dy++) {
                              clear(var3, foot.offset(dx, dy, dz), var13.below());
                           }
                        }
                     }
                     put(var3, foot, ModBlocks.WARD_PYLON.get().defaultBlockState(), var2, var1.getItemInHand(), var7);
                  }
               }
         }

         var3.playSound(null, var8, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8F, 0.7F);
         var2.displayClientMessage(
            var7[1] == 0
               ? Component.translatable("item.riftwalk.rift_builder.built", new Object[]{var6.label(), var7[0]}).withStyle(ChatFormatting.AQUA)
               : Component.translatable("item.riftwalk.rift_builder.blocked", new Object[]{var6.label(), var7[0], var7[1]}).withStyle(ChatFormatting.GOLD),
            true
         );
         return InteractionResult.CONSUME;
      }
   }

   /** Where a pylon can stand in this column: the first open cell with solid ground under it, looking 6 up and 8 down. Leaves and logs are not ground. */
   @Nullable
   private static BlockPos groundAt(ServerLevel var0, BlockPos var1) {
      for (int var2 = 6; var2 >= -8; var2--) {
         BlockPos var3 = var1.above(var2);
         BlockState var4 = var0.getBlockState(var3.below());
         if (var4.is(ModBlocks.WARD_PYLON.get())) {
            return var3.below();
         }
         boolean var5 = !var4.canBeReplaced() && !var4.is(BlockTags.LEAVES) && !var4.is(BlockTags.LOGS) && var4.isSolidRender(var0, var3.below());
         if (var5) {
            return var3;
         }
      }
      return null;
   }

   private static void lay(ServerLevel var0, List<BlockPos> var1, BlockPos var2, int[] var3) {
      for (BlockPos var5 : var1) {
         Block var6 = var5.equals(var2) ? (Block)ModBlocks.RIFT_POWER_PORT.get() : (Block)ModBlocks.RIFT_FRAME.get();
         BlockState var7 = var0.getBlockState(var5);
         if (!var7.is(var6)) {
            if (ModBlocks.isGate(var7)) {
               // (review 2.161 B1) a gate's controller is in the floor layer: let it take its own body, desk, consoles
               // and opening away before the floor block goes in its place
               var0.setBlock(var5, Blocks.AIR.defaultBlockState(), 3);
            } else if (!var7.canBeReplaced() && !var0.isEmptyBlock(var5)) {
               var0.removeBlockEntity(var5);
            }

            var0.setBlock(var5, var6.defaultBlockState(), 3);
            var3[0]++;
         }
      }
   }

   private static void put(ServerLevel var0, BlockPos var1, BlockState var2, Player var3, ItemStack var4, int[] var5) {
      if (var0.getBlockState(var1).is(var2.getBlock())) {
         var5[1]++;
      } else {
         var0.setBlock(var1, var2, 3);
         var2.getBlock().setPlacedBy(var0, var1, var2, var3, var4);
         var5[0]++;
      }
   }

   private static void clearSpace(ServerLevel var0, RiftBuilderItem.Machine var1, BlockPos var2, Direction var3) {
      Direction var4 = var3.getOpposite();
      Direction var5 = var4.getCounterClockWise();
      switch (var1) {
         case SPIRE:
            for (int var10 = -9; var10 <= 9; var10++) {
               for (int var14 = -9; var14 <= 9; var14++) {
                  for (int var18 = 0; var18 <= 6; var18++) {
                     clear(var0, var2.offset(var10, var18, var14), var2);
                  }
               }
            }

            for (int var11 = -4; var11 <= 4; var11++) {
               for (int var15 = 9; var15 <= 13; var15++) {
                  for (int var19 = 0; var19 <= 5; var19++) {
                     clear(var0, var2.offset(var4.getStepX() * var15 + var5.getStepX() * var11, var19, var4.getStepZ() * var15 + var5.getStepZ() * var11), var2);
                  }
               }
            }

            for (int var12 = -7; var12 <= 7; var12++) {
               for (int var16 = -7; var16 <= 7; var16++) {
                  for (int var20 = 7; var20 <= 78; var20++) {
                     clear(var0, var2.offset(var12, var20, var16), var2);
                  }
               }
            }
            break;
         case FIELD:
            for (int var9 = -3; var9 <= 3; var9++) {
               for (int var13 = -3; var13 <= 3; var13++) {
                  for (int var17 = 0; var17 <= 10; var17++) {
                     clear(var0, var2.offset(var9, var17, var13), var2);
                  }
               }
            }
            break;
         case COURIER:
            // 2.150 (review B4): the launch tube's space, 7 x 7 and 14 high
            for (int dx = -3; dx <= 3; dx++) {
               for (int dz = -3; dz <= 3; dz++) {
                  for (int dy = 0; dy < CourierTube.HEIGHT; dy++) {
                     clear(var0, var2.offset(dx, dy, dz), var2);
                  }
               }
            }
            break;
         case GATE:
         case GATE_LARGE:
            // 2.161: the gate's space, 15 x 7 and 14 high, over its platform (var2 is the first layer above the floor)
            GateShape csh = GateShape.of(var1 == RiftBuilderItem.Machine.GATE_LARGE);
            for (int ga = -csh.halfAlong; ga <= csh.halfAlong; ga++) {
               for (int gd = -csh.halfDeep; gd <= csh.halfDeep; gd++) {
                  for (int dy = 0; dy < csh.height; dy++) {
                     BlockPos gp = var2.offset(GateShape.turn(ga, dy, gd, var3));
                     if (dy == 0 && CreateHook.isTrack(var0.getBlockState(gp))) {
                        continue;         // 2.165: train track on the deck is kept (a line through the gate)
                     }
                     clear(var0, gp, var2.below());
                  }
               }
            }
            break;
         case GENERATOR:
            for (BlockPos var7 : RiftProjectorMultiblock.platform(var2, var3)) {
               for (int var8 = 1; var8 <= 14; var8++) {
                  clear(var0, var7.above(var8), var2);
               }
            }
      }
   }

   private static void clear(ServerLevel var0, BlockPos var1, BlockPos var2) {
      if (!var1.equals(var2) && !var0.isEmptyBlock(var1)) {
         BlockState var3 = var0.getBlockState(var1);
         if (var3.is(ModBlocks.RIFT_COURIER.get()) || var3.is(ModBlocks.CHRONO_LOOM.get()) || ModBlocks.isGate(var3)) {
            // (review A4) these look after themselves when they go: contents handed back, body and consoles taken away
            var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 3);
            return;
         }
         var0.removeBlockEntity(var1);
         var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 18);
      }
   }

   public boolean canAttackBlock(BlockState var1, Level var2, BlockPos var3, Player var4) {
      if (!var4.getAbilities().instabuild) {
         return true;
      }

      BlockPos var5 = findMachine(var2, var3);
      if (var5 == null) {
         return true;
      }

      if (var2 instanceof ServerLevel var6) {
         MutableComponent var7 = var2.getBlockState(var5).getBlock().getName();
         wreck(var6, var5);
         var6.playSound(null, var5, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6F, 1.4F);
         var4.displayClientMessage(Component.translatable("item.riftwalk.rift_builder.removed", new Object[]{var7}).withStyle(ChatFormatting.AQUA), true);
      }

      return false;
   }

   @Nullable
   private static BlockPos findMachine(Level var0, BlockPos var1) {
      BlockState var2 = var0.getBlockState(var1);
      if (var2.is(ModBlocks.CHRONO_LOOM.get()) || var2.is(ModBlocks.RIFT_COURIER.get()) || var2.is(ModBlocks.WARD_CONSOLE.get()) || var2.is(ModBlocks.WARD_PYLON.get())
         || ModBlocks.isGate(var2)) {
         return var1;
      }
      // 2.161: any part of a Rift Gate: its body, its desk and consoles, its platform
      RiftGateBlockEntity gate = RiftGateBlockEntity.at(var0, var1);
      if (gate == null) {
         gate = RiftGateBlockEntity.overFloor(var0, var1);
      }
      if (gate != null) {
         return gate.getBlockPos();
      }
      // 2.150 (review B4): a formed tube's bay block is shut inside its breech, so any block of its body or platform
      // finds it (and the Loom's likewise). These used to fall through to the nearest Spire
      RiftCourierBlockEntity bay = CourierTube.bayAt(var0, var1);
      if (bay == null) {
         bay = CourierTube.overFloor(var0, var1);
      }
      if (bay != null) {
         return bay.getBlockPos();
      }
      RiftLoomBlockEntity loom = RiftLoomBlockEntity.at(var0, var1);
      if (loom == null) {
         loom = RiftLoomBlockEntity.overFloor(var0, var1);
      }
      if (loom != null) {
         return loom.getBlockPos();
      }

      if (!var2.is((Block)ModBlocks.RIFT_SPIRE.get()) && !var2.is((Block)ModBlocks.RIFT_DESTABILIZER.get()) && !var2.is((Block)ModBlocks.RIFT_PROJECTOR.get())) {
         if (var2.is((Block)ModBlocks.RIFT_STRUCTURE.get()) || var2.is((Block)ModBlocks.RIFT_LADDER.get())) {
            RiftSpireBlockEntity var3 = RiftSpireBlockEntity.near(var0, var1);
            if (var3 != null) {
               return var3.getBlockPos();
            }
         }

         RiftSpireBlockEntity var6 = RiftSpireBlockEntity.onRing(var0, var1);
         if (var6 != null) {
            return var6.getBlockPos();
         } else {
            RiftDestabilizerBlockEntity var4 = RiftDestabilizerPartBlock.controllerOf(var0, var1);
            if (var4 == null || !var2.is(FLOOR) && !(var2.getBlock() instanceof RiftDestabilizerPartBlock)) {
               boolean var5 = var2.is(FLOOR) || BuiltInRegistries.BLOCK.getKey(var2.getBlock()).getNamespace().equals("riftwalk");
               return var5 ? RiftProjectorMultiblock.findController(var0, var1) : null;
            } else {
               return var4.getBlockPos();
            }
         }
      } else {
         return var1;
      }
   }

   private static void wreck(ServerLevel var0, BlockPos var1) {
      BlockState var2 = var0.getBlockState(var1);
      if (var2.is(ModBlocks.WARD_PYLON.get()) && var0.getBlockEntity(var1) instanceof WardPylonBlockEntity pylon) {
         // a pylon of a ward: the whole ward goes, found through its console. One that belongs to no console goes alone
         BlockPos desk = pylon.console();
         if (desk != null && var0.isLoaded(desk) && var0.getBlockState(desk).is(ModBlocks.WARD_CONSOLE.get())) {
            var1 = desk;
            var2 = var0.getBlockState(desk);
         } else {
            var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 3);
            return;
         }
      }
      if (var2.is(ModBlocks.WARD_CONSOLE.get())) {
         // the console's pylons (each takes its own tower and foot), the console (it takes its panels), the port under it
         if (var0.getBlockEntity(var1) instanceof WardConsoleBlockEntity ward) {
            for (BlockPos at : ward.rosterNow()) {
               if (var0.isLoaded(at) && var0.getBlockState(at).is(ModBlocks.WARD_PYLON.get())) {
                  var0.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
         var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 3);
         if (var0.getBlockState(var1.below()).is(ModBlocks.RIFT_POWER_PORT.get())) {
            var0.setBlock(var1.below(), Blocks.AIR.defaultBlockState(), 3);
         }
         return;
      }
      if (ModBlocks.isGate(var2)) {
         // 2.161: the gate takes its body, its opening, its desk and consoles with it (and lets its partner go); its platform goes too
         Direction gateFacing = var2.getValue(RiftGateBlock.FACING);
         GateShape wsh = GateShape.of(var2.is(ModBlocks.RIFT_GATE_LARGE.get()));
         var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 3);
         for (int ga = -wsh.halfAlong; ga <= wsh.halfAlong; ga++) {
            for (int gd = -wsh.halfDeep; gd <= wsh.halfDeep; gd++) {
               BlockPos at = var1.offset(GateShape.turn(ga, 0, gd, gateFacing));
               if (var0.getBlockState(at).is(FLOOR)) {
                  var0.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
         return;
      }
      if (var2.is(ModBlocks.RIFT_COURIER.get())) {
         // the bay takes its tube and consoles with it and drops whatever it held; its platform goes too
         var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 3);
         for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
               if (var0.getBlockState(var1.offset(dx, -1, dz)).is(FLOOR)) {
                  var0.setBlock(var1.offset(dx, -1, dz), Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
         return;
      }
      if (var2.is(ModBlocks.CHRONO_LOOM.get())) {
         var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 3);
         for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
               if (var0.getBlockState(var1.offset(dx, -1, dz)).is(FLOOR)) {
                  var0.setBlock(var1.offset(dx, -1, dz), Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
         return;
      }
      ArrayList var3 = new ArrayList();
      byte var4;
      if (var2.is((Block)ModBlocks.RIFT_SPIRE.get())) {
         int var5 = 6;

         for (int var6 = -var5; var6 <= var5; var6++) {
            for (int var7 = -var5; var7 <= var5; var7++) {
               var3.add(var1.offset(var6, -1, var7));
            }
         }

         var4 = 14;
      } else if (var2.is((Block)ModBlocks.RIFT_DESTABILIZER.get())) {
         for (int var11 = -2; var11 <= 2; var11++) {
            for (int var15 = -2; var15 <= 2; var15++) {
               var3.add(var1.offset(var11, -1, var15));
            }
         }

         var4 = 3;
      } else {
         Direction var12 = var2.hasProperty(RiftProjectorBlock.FACING) ? (Direction)var2.getValue(RiftProjectorBlock.FACING) : Direction.NORTH;
         var3.addAll(RiftProjectorMultiblock.platform(var1, var12));
         var4 = 8;
      }

      var0.setBlock(var1, Blocks.AIR.defaultBlockState(), 3);

      for (BlockPos var16 : (java.lang.Iterable<BlockPos>)(Object)(var3)) {
         if (var0.getBlockState(var16).is(FLOOR)) {
            var0.setBlock(var16, Blocks.AIR.defaultBlockState(), 3);
         }
      }

      int var14 = var2.is((Block)ModBlocks.RIFT_SPIRE.get()) ? 80 : 20;

      for (int var17 = -var4; var17 <= var4; var17++) {
         for (int var18 = -var4; var18 <= var4; var18++) {
            for (int var8 = 0; var8 <= var14; var8++) {
               BlockPos var9 = var1.offset(var17, var8, var18);
               BlockState var10 = var0.getBlockState(var9);
               if (var10.is((Block)ModBlocks.RIFT_STRUCTURE.get())
                  || var10.is((Block)ModBlocks.RIFT_LADDER.get())
                  || var10.is((Block)ModBlocks.RIFT_LIGHT.get())
                  || var10.getBlock() instanceof RiftDestabilizerPartBlock) {
                  var0.setBlock(var9, Blocks.AIR.defaultBlockState(), 18);
               }
            }
         }
      }
   }

   public void appendHoverText(ItemStack var1, TooltipContext var2, List<Component> var3, TooltipFlag var4) {
      var3.add(Component.translatable("item.riftwalk.rift_builder.mode", new Object[]{mode(var1).label()}).withStyle(ChatFormatting.LIGHT_PURPLE));
      var3.add(Component.translatable("item.riftwalk.rift_builder.tip1").withStyle(ChatFormatting.GRAY));
      var3.add(Component.translatable("item.riftwalk.rift_builder.tip2").withStyle(ChatFormatting.GRAY));
      var3.add(Component.translatable("item.riftwalk.rift_builder.tip4").withStyle(ChatFormatting.GRAY));
      var3.add(Component.translatable("item.riftwalk.rift_builder.tip3").withStyle(ChatFormatting.DARK_GRAY));
   }

   public boolean isFoil(ItemStack var1) {
      return true;
   }

   public enum Machine {
      SPIRE("rift_spire"),
      FIELD("rift_destabilizer"),
      GENERATOR("rift_projector"),
      LOOM("chrono_loom"),
      COURIER("rift_courier"),
      WARD("ward_console"),
      GATE("rift_gate"),
      GATE_LARGE("rift_gate_large"),
      // 3.0 (owner: "the control room is not on a wand")
      CONTROL_ROOM("rift_relay");

      final String id;

      Machine(String nullxx) {
         this.id = nullxx;
      }

      Component label() {
         return this == CONTROL_ROOM ? Component.translatable("item.riftwalk.rift_builder.control_room") : Component.translatable("block.riftwalk." + this.id);
      }
   }
}
