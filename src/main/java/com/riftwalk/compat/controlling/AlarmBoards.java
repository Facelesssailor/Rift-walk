package com.riftwalk.compat.controlling;

import com.riftwalk.machine.LinkHost;
import com.riftwalk.machine.RiftChannels;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 3.3 (owner picked from the real-control-room proposal: "do 1 2 3 4 5 6"): the upright boards mounted on top of a
 * machine's desk, as on a power-station benchboard with its vertical board above. Each is a Create Controlling console
 * on the wall face, one block above its host console, facing the operator:
 *
 * - an ALARMS board for each machine (above its status console, or its main one): every alarm window of the machine
 *   in one place (annunciators with Control Extras, lamps without). 3.5.1 (owner: "remove first out"): the FIRST OUT
 *   readout is gone;
 * - the Lance's SAFETY board above the Lance console: the arming key, the code lock, ARMED and the Lance's fault.
 *
 * A board goes up when its host console is placed, comes back if it is taken away while the host stands, and goes with
 * the host. Kept in the world's saved data; looked over once a second.
 */
public final class AlarmBoards extends SavedData {
   /** One alarm window: its channel, its caption, red (trip, fault) or orange (warning), and the lamp it is without Control Extras. */
   public record Alarm(String name, LinkHost.Channel channel, String caption, String tone, String lamp, String label) {
   }

   private static final Map<String, List<Alarm>> ALARMS = new HashMap<>();
   /** Host console design -> the board above it. */
   static final Map<String, String> HOSTS = new HashMap<>();

   static {
      Alarm fault = new Alarm("fault", RiftChannels.FAULT, "FAULT", "red", "red", "FAULT");
      ALARMS.put("generator", List.of(fault,
         new Alarm("overload", RiftChannels.OVERLOAD, "OVERLOAD", "red", "red", "O/LOAD"),
         new Alarm("cascade", RiftChannels.CASCADE, "CASCADE", "red", "red", "CASCADE"),
         new Alarm("power_loss", RiftChannels.POWER_LOSS, "NO POWER", "orange", "orange", "NO PWR"),
         new Alarm("lockout", RiftChannels.LOCKOUT, "LOCKOUT", "red", "red", "LOCKED")));
      ALARMS.put("spire", List.of(fault,
         new Alarm("overload", RiftChannels.OVERLOAD, "OVERLOAD", "red", "red", "O/LOAD"),
         new Alarm("burnt", RiftChannels.BURNT, "BURNT", "red", "red", "BURNT")));
      ALARMS.put("destabilizer", List.of(fault,
         new Alarm("overload", RiftChannels.OVERLOAD, "OVERLOAD", "red", "red", "O/LOAD"),
         new Alarm("power_loss", RiftChannels.POWER_LOSS, "NO POWER", "orange", "orange", "NO PWR")));
      ALARMS.put("gate", List.of(fault, new Alarm("warn", RiftChannels.GATE_WARN, "AT LIMIT", "orange", "orange", "LIMIT")));
      ALARMS.put("loom", List.of(fault));
      ALARMS.put("courier", List.of(fault));
      ALARMS.put("ward", List.of(fault));
      ALARMS.put("lance", List.of(fault));
      HOSTS.put("generator_status", "generator_alarms");
      HOSTS.put("spire_status", "spire_alarms");
      HOSTS.put("destabilizer_control", "destabilizer_alarms");
      HOSTS.put("loom_status", "loom_alarms");
      HOSTS.put("courier_dispatch", "courier_alarms");
      HOSTS.put("ward_console", "ward_alarms");
      HOSTS.put("gate_control", "gate_alarms");
      HOSTS.put("lance_control", "lance_safety");
   }

   public static List<Alarm> alarms(String kind) {
      return ALARMS.getOrDefault(kind, List.of());
   }

   record Board(ResourceKey<Level> dim, BlockPos pos, BlockPos host, BlockPos machine, String kind, String design, Direction facing, List<BlockPos> back) {
      Board(ResourceKey<Level> dim, BlockPos pos, BlockPos host, BlockPos machine, String kind, String design, Direction facing) {
         this(dim, pos, host, machine, kind, design, facing, new ArrayList<>());
      }
   }

   /** 3.5.1: boards put up again once a session (so a board made before the first-out readout went loses it). */
   private static final java.util.Set<String> FRESH = java.util.concurrent.ConcurrentHashMap.newKeySet();

   private final List<Board> boards = new ArrayList<>();
   public static AlarmBoards of(MinecraftServer s) {
      return s.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(AlarmBoards::new, AlarmBoards::load, null), "riftwalk_alarm_boards");
   }

   /** A host console was placed: its board goes up above it (if the space is clear). */
   static void hostPlaced(Level l, BlockPos host, Direction facing, BlockPos machine, String design) {
      String board = HOSTS.get(design);
      if (board == null || !(l instanceof ServerLevel sl) || ControllingConsoles.addon() == null) {
         return;
      }
      String kind = design.substring(0, design.indexOf('_'));
      AlarmBoards ab = of(sl.getServer());
      BlockPos at = host.above();
      for (Board old : new ArrayList<>(ab.boards)) {
         if (old.dim.equals(sl.dimension()) && old.pos.equals(at)) {
            if (old.facing != facing) {
               takeDown(sl, old);
            } else {
               ab.boards.remove(old);
               ab.boards.add(new Board(sl.dimension(), at.immutable(), host.immutable(), machine.immutable(), kind, board, facing, old.back));
               ab.setDirty();
               stand(sl, ab.boards.get(ab.boards.size() - 1));
               return;
            }
            ab.boards.remove(old);
         }
      }
      ab.boards.add(new Board(sl.dimension(), at.immutable(), host.immutable(), machine.immutable(), kind, board, facing));
      ab.setDirty();
      stand(sl, ab.boards.get(ab.boards.size() - 1));
   }

   private static void stand(ServerLevel l, Board b) {
      net.minecraft.world.level.block.state.BlockState st = l.getBlockState(b.pos);
      if (ControllingConsoles.isConsole(st) && FRESH.add(b.dim.location() + "@" + b.pos.asLong())) {
         l.removeBlock(b.pos, false);
         st = l.getBlockState(b.pos);
      }
      if (!ControllingConsoles.isConsole(st) && st.canBeReplaced()) {
         FRESH.add(b.dim.location() + "@" + b.pos.asLong());
         ControllingConsoles.putBoard(l, b.pos, b.facing.getOpposite(), b.machine, b.design);
      } else if (ControllingConsoles.isConsole(st)) {
         // 3.5.1: a board turned with its host (it faces the operator, the way the host's operator looks)
         ControllingConsoles.face(l, b.pos, b.facing.getOpposite());
      }
      backing(l, b);
   }

   /**
    * 3.5.1 (owner: "some of them are just randomly floating"): a board hangs on the block behind it, on the machine's
    * side. Where that is open, a dark post (polished blackstone wall) goes up to it from the first solid block below,
    * at most four high, like the stand of a power station's vertical board; where nothing solid is that close, none.
    */
   private static void backing(ServerLevel l, Board b) {
      BlockPos top = b.pos.relative(b.facing);
      net.minecraft.world.level.block.state.BlockState st = l.getBlockState(top);
      if (!b.back.isEmpty() || !st.canBeReplaced()) {
         return;
      }
      List<BlockPos> col = new ArrayList<>();
      BlockPos p = top;
      for (int i = 0; i < 4; i++) {
         if (!l.getBlockState(p).canBeReplaced()) {
            break;
         }
         col.add(p.immutable());
         p = p.below();
      }
      net.minecraft.world.level.block.state.BlockState foot = l.getBlockState(p);
      if (foot.canBeReplaced() || ControllingConsoles.isConsole(foot) || foot.getCollisionShape(l, p).isEmpty()) {
         return;
      }
      net.minecraft.world.level.block.state.BlockState cas = net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
      for (BlockPos c : col) {
         l.setBlock(c, cas, 3);
      }
      b.back.addAll(col);
      of(l.getServer()).setDirty();
   }

   private static void takeDown(ServerLevel l, Board b) {
      for (BlockPos c : b.back) {
         if (l.getBlockState(c).is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_WALL)) {
            l.removeBlock(c, false);
         }
      }
   }

   /** Is this one of the boards (a machine's, so it cannot be mined while the machine stands)? */
   public static boolean isBoard(Level l, BlockPos p) {
      if (!(l instanceof ServerLevel sl)) {
         return false;
      }
      for (Board b : of(sl.getServer()).boards) {
         if (b.dim.equals(sl.dimension()) && b.pos.equals(p)) {
            return true;
         }
      }
      return false;
   }

   @EventBusSubscriber(modid = "riftwalk")
   public static final class Ticker {
      @SubscribeEvent
      public static void tick(ServerTickEvent.Post e) {
         MinecraftServer s = e.getServer();
         if (s.getTickCount() % 20 != 9) {
            return;
         }
         AlarmBoards ab = of(s);
         boolean changed = false;
         for (Board b : new ArrayList<>(ab.boards)) {
            ServerLevel l = s.getLevel(b.dim);
            if (l == null || !l.isLoaded(b.pos) || !l.isLoaded(b.host)) {
               continue;
            }
            if (!ControllingConsoles.isConsole(l.getBlockState(b.host))) {
               // the host has gone (the machine broke, or its console was cleared away): the board goes with it
               if (ControllingConsoles.isConsole(l.getBlockState(b.pos))) {
                  l.removeBlock(b.pos, false);
               }
               takeDown(l, b);
               ab.boards.remove(b);
               changed = true;
               continue;
            }
            stand(l, b);
         }
         if (changed) {
            ab.setDirty();
         }
      }
   }

   private static AlarmBoards load(CompoundTag t, Provider r) {
      AlarmBoards ab = new AlarmBoards();
      for (net.minecraft.nbt.Tag e0 : t.getList("Boards", 10)) {
         CompoundTag e = (CompoundTag)e0;
         Direction f = Direction.byName(e.getString("Facing"));
         ab.boards.add(new Board(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(e.getString("Dim"))), BlockPos.of(e.getLong("Pos")),
            BlockPos.of(e.getLong("Host")), BlockPos.of(e.getLong("Machine")), e.getString("Kind"), e.getString("Design"), f == null ? Direction.NORTH : f));
         for (long q : e.getLongArray("Back")) {
            ab.boards.get(ab.boards.size() - 1).back.add(BlockPos.of(q));
         }
      }
      return ab;
   }

   @Override
   public CompoundTag save(CompoundTag t, Provider r) {
      ListTag l = new ListTag();
      for (Board b : this.boards) {
         CompoundTag e = new CompoundTag();
         e.putString("Dim", b.dim.location().toString());
         e.putLong("Pos", b.pos.asLong());
         e.putLong("Host", b.host.asLong());
         e.putLong("Machine", b.machine.asLong());
         e.putString("Kind", b.kind);
         e.putString("Design", b.design);
         e.putString("Facing", b.facing.getSerializedName());
         e.putLongArray("Back", b.back.stream().mapToLong(BlockPos::asLong).toArray());
         l.add(e);
      }
      t.put("Boards", l);
      return t;
   }

}
